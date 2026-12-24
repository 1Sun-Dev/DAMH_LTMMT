package chat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * Kiểm thử tích hợp: khởi động server thật (cổng ngẫu nhiên, thư mục data tạm),
 * dùng java.net.http.WebSocket làm client và socket thô để thử frame sai quy cách.
 * Chạy: ./test.sh   (thêm -Dverbose=true để xem log server)
 */
public final class ChatTest {

    // ===================== CLIENT WEBSOCKET DÙNG java.net.http =====================

    static final class Client implements WebSocket.Listener {
        final String label;
        WebSocket ws;
        final List<Map<String, Object>> inbox = new ArrayList<>();
        private final StringBuilder buf = new StringBuilder();
        volatile boolean closed;
        volatile int closeCode = -1;

        Client(String label) { this.label = label; }

        static Client connect(String label) throws Exception {
            Client c = new Client(label);
            c.ws = HttpClient.newHttpClient().newWebSocketBuilder()
                    .buildAsync(URI.create("ws://localhost:" + port + "/ws"), c).get(5, TimeUnit.SECONDS);
            return c;
        }

        @Override
        public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
            buf.append(data);
            if (last) {
                Map<String, Object> m = Json.parseObject(buf.toString());
                buf.setLength(0);
                synchronized (inbox) { inbox.add(m); inbox.notifyAll(); }
            }
            w.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket w, int code, String reason) {
            closeCode = code;
            closed = true;
            synchronized (inbox) { inbox.notifyAll(); }
            return null;
        }

        @Override
        public void onError(WebSocket w, Throwable error) {
            closed = true;
            synchronized (inbox) { inbox.notifyAll(); }
        }

        void send(Object... kv) { sendRaw(Json.stringify(Json.obj(kv))); }

        void sendRaw(String s) { ws.sendText(s, true).join(); }

        /** Chờ (và lấy ra) tin đầu tiên khớp type + điều kiện. */
        Map<String, Object> await(String type, Predicate<Map<String, Object>> p, long ms) {
            long end = System.currentTimeMillis() + ms;
            synchronized (inbox) {
                while (true) {
                    for (int i = 0; i < inbox.size(); i++) {
                        Map<String, Object> m = inbox.get(i);
                        if (type.equals(m.get("type")) && p.test(m)) return inbox.remove(i);
                    }
                    long left = end - System.currentTimeMillis();
                    if (left <= 0) throw new AssertionError(label + ": không nhận được '" + type + "' như mong đợi");
                    try { inbox.wait(left); } catch (InterruptedException e) { throw new AssertionError(e); }
                }
            }
        }

        Map<String, Object> await(String type) { return await(type, m -> true, 3000); }

        /** Khẳng định KHÔNG có tin nào khớp trong ms mili giây. */
        void expectNone(String type, Predicate<Map<String, Object>> p, long ms) throws InterruptedException {
            Thread.sleep(ms);
            synchronized (inbox) {
                for (Map<String, Object> m : inbox)
                    if (type.equals(m.get("type")) && p.test(m))
                        throw new AssertionError(label + ": nhận '" + type + "' không mong đợi: " + Json.stringify(m));
            }
        }

        void abort() { ws.abort(); }

        /** Xoá các tin cũ còn trong hộp thư (tránh khớp nhầm tin cũ). */
        void clear() { synchronized (inbox) { inbox.clear(); } }
    }

    // ===================== CLIENT SOCKET THÔ (thử frame sai) =====================

    static final class Raw implements AutoCloseable {
        final Socket s;
        final InputStream in;
        final OutputStream out;

        Raw() throws IOException {
            s = new Socket("localhost", port);
            s.setSoTimeout(3000);
            in = s.getInputStream();
            out = s.getOutputStream();
        }

        String http(String request) throws IOException {
            out.write(request.getBytes(StandardCharsets.UTF_8));
            out.flush();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] tmp = new byte[4096];
            int n;
            try {
                while ((n = in.read(tmp)) > 0) {
                    b.write(tmp, 0, n);
                    if (b.toString("ISO-8859-1").contains("\r\n\r\n") && request.contains("Upgrade")) break;
                }
            } catch (java.net.SocketTimeoutException ignored) { }
            return b.toString("UTF-8");
        }

        Raw handshake() throws IOException {
            // Khoá mẫu trong RFC 6455 mục 1.3 -> Accept phải là s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
            String resp = http("GET /ws HTTP/1.1\r\nHost: localhost\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                    + "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nSec-WebSocket-Version: 13\r\n\r\n");
            check(resp.startsWith("HTTP/1.1 101"), "bắt tay phải trả 101, nhận: " + resp);
            check(resp.contains("Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo="), "Sec-WebSocket-Accept sai");
            return this;
        }

        /** Gửi frame client -> server với mask (hoặc không mask nếu masked=false). */
        void frame(boolean fin, int opcode, byte[] payload, boolean masked) throws IOException {
            ByteArrayOutputStream f = new ByteArrayOutputStream();
            f.write((fin ? 0x80 : 0) | opcode);
            int m = masked ? 0x80 : 0;
            int n = payload.length;
            if (n < 126) f.write(m | n);
            else if (n <= 0xFFFF) { f.write(m | 126); f.write(n >> 8); f.write(n); }
            else { f.write(m | 127); for (int k = 7; k >= 0; k--) f.write((int) ((long) n >> (8 * k))); }
            byte[] key = {0x11, 0x22, 0x33, 0x44};
            if (masked) f.write(key);
            for (int k = 0; k < n; k++) f.write(masked ? payload[k] ^ key[k & 3] : payload[k]);
            out.write(f.toByteArray());
            out.flush();
        }

        void text(String s) throws IOException { frame(true, 1, s.getBytes(StandardCharsets.UTF_8), true); }

        /** Đọc 1 frame server -> client: trả về [opcode, payload]. */
        /** Đọc 1 frame, tự bỏ qua PING định kỳ của server. */
        Object[] read() throws IOException {
            while (true) {
                Object[] f = readAny();
                if ((Integer) f[0] != 9) return f;
            }
        }

        /** Đọc 1 frame bất kỳ (kể cả PING). */
        Object[] readAny() throws IOException {
            int b0 = in.read(), b1 = in.read();
            if (b0 < 0 || b1 < 0) return new Object[]{-1, new byte[0]};
            long len = b1 & 0x7F;
            if (len == 126) len = (in.read() << 8) | in.read();
            else if (len == 127) { len = 0; for (int k = 0; k < 8; k++) len = (len << 8) | in.read(); }
            byte[] p = in.readNBytes((int) len);
            return new Object[]{b0 & 0x0F, p};
        }

        /** Đọc tới khi gặp close frame, trả về mã đóng. */
        int readCloseCode() throws IOException {
            for (int k = 0; k < 50; k++) {
                Object[] f = read();
                int op = (Integer) f[0];
                byte[] p = (byte[]) f[1];
                if (op == -1) return -1;
                if (op == 8) return p.length >= 2 ? ((p[0] & 0xFF) << 8) | (p[1] & 0xFF) : 1005;
            }
            return -2;
        }

        @Override
        public void close() throws IOException { s.close(); }
    }

    // ===================== KHUNG CHẠY TEST =====================

    static int port;
    static int passed, failed;
    static final List<String> report = new ArrayList<>();

    interface Body { void run() throws Exception; }

    static void test(String name, Body body) {
        long t0 = System.currentTimeMillis();
        try {
            body.run();
            passed++;
            report.add("  ĐẠT    " + name + " (" + (System.currentTimeMillis() - t0) + " ms)");
            System.out.println("[ĐẠT]    " + name);
        } catch (Throwable e) {
            failed++;
            report.add("  TRƯỢT  " + name + " -> " + e.getMessage());
            System.out.println("[TRƯỢT]  " + name + " -> " + e);
            e.printStackTrace(System.out);
        }
    }

    static void check(boolean cond, String msg) { if (!cond) throw new AssertionError(msg); }

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Object o) { return (Map<String, Object>) o; }

    @SuppressWarnings("unchecked")
    static List<Object> list(Object o) { return (List<Object>) o; }

    static Map<String, Object> msgOf(Map<String, Object> ev) { return map(ev.get("message")); }

    // Trạng thái dùng chung giữa các test
    static Client a1, a2;
    static final Client[] cust = new Client[10];
    static final String[] sid = new String[10];
    static final String[] token = new String[10];
    static final Map<String, Client> agentOf = new HashMap<>();
    static int t2Index;
    static final String NV1 = "Nguyễn Văn An", NV2 = "Trần Thị Bình";

    static Path data3;
    static Main.Running srv3;
    static Client mon, b1;      // trang giám sát và nhân viên nv1 trên server 3
    static String b1Token, cus3Token, cus3Sid;
    static Client cus3;

    /** Có trong danh sách kết nối của snapshot giám sát không (so khớp cổng phía client). */
    static Map<String, Object> connByPort(Map<String, Object> snap, int localPort) {
        for (Object o : list(snap.get("conns"))) {
            Map<String, Object> c = map(o);
            if (String.valueOf(c.get("remote")).endsWith(":" + localPort)) return c;
        }
        return null;
    }

    static void testMonitor() throws Exception {
        // --- Quyền: khách / không đăng nhập / token giả / sai mật khẩu đều bị từ chối ---
        Client cus = Client.connect("khách-thử-giám-sát");
        cus.send("type", "customer_join", "name", "Khách Giám Sát", "issue", "Thử quyền");
        Map<String, Object> jn = cus.await("joined");
        cus3 = cus;
        cus3Token = (String) jn.get("token");
        cus3Sid = (String) map(jn.get("session")).get("id");
        cus.send("type", "monitor_subscribe", "username", "nv1", "password", "matkhau1");
        cus.await("error", m -> String.valueOf(m.get("message")).contains("định danh"), 3000);
        Client x = Client.connect("giám-sát-trái-phép");
        x.send("type", "monitor_subscribe");
        x.await("monitor_error");
        x.send("type", "monitor_subscribe", "token", "token-gia-mao");
        x.await("monitor_error");
        x.send("type", "monitor_subscribe", "username", "nv2", "password", "sai");
        x.await("monitor_error");
        x.expectNone("monitor", m -> true, 1300); // không nhận được số liệu nào

        // --- Đăng nhập giám sát bằng mật khẩu nv2: KHÔNG được tính là nhân viên online ---
        mon = Client.connect("giám-sát-nv2");
        mon.send("type", "monitor_subscribe", "username", "nv2", "password", "matkhau2");
        String monToken = (String) mon.await("monitor_ok").get("token");
        cus.await("status", m -> "waiting".equals(m.get("status")), 3000);
        cus.expectNone("status", m -> "active".equals(m.get("status")), 800); // không có ai nhận khách
        mon.send("type", "msg", "sessionId", "x", "text", "giám sát gửi tin");
        mon.await("error", m -> String.valueOf(m.get("message")).contains("giám sát"), 3000);
        mon.send("type", "transfer", "sessionId", "x", "to", "nv1");
        mon.await("error", m -> String.valueOf(m.get("message")).contains("giám sát"), 3000);
        mon.send("type", "end_session", "sessionId", "x");
        mon.await("error", m -> String.valueOf(m.get("message")).contains("giám sát"), 3000);

        // nv1 đăng nhập thật -> khách được phân cho nv1; danh sách nhân viên báo nv2 offline
        b1 = Client.connect("nv1-srv3");
        b1.send("type", "agent_login", "username", "nv1", "password", "matkhau1");
        b1Token = (String) b1.await("login_ok", m -> true, 5000).get("token");
        cus.await("status", m -> "active".equals(m.get("status")) && NV1.equals(m.get("agentName")), 3000);
        Map<String, Object> ag = b1.await("agents", m -> true, 3000);
        for (Object o : list(ag.get("agents"))) {
            Map<String, Object> a = map(o);
            if ("nv2".equals(a.get("username"))) check(Boolean.FALSE.equals(a.get("online")), "trang giám sát không được tính nv2 online");
        }
        String secretText = "Nội dung bí mật 123 🔒";
        cus.send("type", "msg", "text", secretText);
        b1.await("message", m -> secretText.equals(msgOf(m).get("text")), 3000);

        // --- Đăng nhập giám sát bằng token của trang nhân viên, và bằng token giám sát cũ ---
        Client mon2 = Client.connect("giám-sát-bằng-token-nv");
        mon2.send("type", "monitor_subscribe", "token", b1Token);
        mon2.await("monitor_ok");
        Client mon3 = Client.connect("giám-sát-kết-nối-lại");
        mon3.send("type", "monitor_subscribe", "token", monToken);
        mon3.await("monitor_ok");
        mon3.await("monitor", m -> true, 2500);

        // --- RTT: client thô trả PONG lạ trước (phải bị bỏ qua), sau đó trả đúng PONG trễ 150 ms ---
        try (Raw r = new Raw().handshake()) {
            int lp = r.s.getLocalPort();
            r.text("{\"type\":\"customer_join\",\"name\":\"Khách RTT\",\"issue\":\"đo RTT\"}");
            Object[] f;
            do { f = r.readAny(); } while ((Integer) f[0] != 9);
            check(((byte[]) f[1]).length == 8, "PING phải mang 8 byte nanoTime");
            r.frame(true, 10, new byte[]{1, 2, 3, 4, 5, 6, 7, 8}, true);   // PONG payload sai
            r.frame(true, 10, "tu-phat".getBytes(StandardCharsets.UTF_8), true); // PONG tự phát
            mon.clear();
            Map<String, Object> snap = mon.await("monitor", m -> connByPort(m, lp) != null, 2500);
            check(connByPort(snap, lp).get("rttMs") == null, "PONG lạ không được tính RTT");
            long end = System.currentTimeMillis() + 2500;
            while (System.currentTimeMillis() < end) {
                f = r.readAny();
                if ((Integer) f[0] == 9) {
                    Thread.sleep(150);
                    r.frame(true, 10, (byte[]) f[1], true); // trả đúng payload
                }
            }
            mon.clear();
            snap = mon.await("monitor", m -> connByPort(m, lp) != null && connByPort(m, lp).get("rttMs") != null, 2500);
            Map<String, Object> rc = connByPort(snap, lp);
            double rtt = ((Number) rc.get("rttMs")).doubleValue();
            check(rtt >= 150 && rtt < 2000, "RTT phải >= 150 ms (đã trễ cố ý), đo được " + rtt);
            check(Json.num(rc, "framesIn", 0) >= 4 && Json.num(rc, "bytesIn", 0) > 0 && Json.num(rc, "framesOut", 0) > 0, "đếm frame/byte sai");
            check(String.valueOf(rc.get("role")).startsWith("khách"), "vai trò phải là khách");
            long rid = Json.num(rc, "id", -1);
            boolean sawPong = false;
            for (Object o : list(snap.get("frames"))) {
                Map<String, Object> fr = map(o);
                if (Json.num(fr, "conn", 0) == rid && Json.num(fr, "op", 0) == 10 && "in".equals(fr.get("dir"))
                        && Boolean.TRUE.equals(fr.get("mask")) && Json.num(fr, "len", 0) == 8) sawPong = true;
            }
            check(sawPong, "bảng frame phải có PONG vào, mask=1, dài 8");
        }

        // --- Nội dung snapshot: đủ trường, không lộ token/mật khẩu/nội dung tin ---
        Map<String, Object> snap = mon.await("monitor", m -> true, 2500);
        String js = Json.stringify(snap);
        for (String secret : new String[]{b1Token, monToken, "matkhau", secretText, "Nội dung bí mật"})
            check(!js.contains(secret), "snapshot giám sát bị lộ: " + secret);
        Map<String, Object> sv = map(snap.get("server"));
        check(Json.num(sv, "connections", 0) >= 5 && Json.num(sv, "threads", 0) > 0, "số kết nối/luồng sai");
        check(!list(snap.get("history")).isEmpty(), "thiếu lịch sử frame/giây");
        List<Object> frames = list(snap.get("frames"));
        check(!frames.isEmpty() && frames.size() <= 100, "bảng frame phải có 1..100 dòng");
        Set<String> keys = new HashSet<>(Arrays.asList("ts", "conn", "dir", "op", "fin", "mask", "len"));
        for (Object o : frames) check(map(o).keySet().equals(keys), "frame chỉ được có header: " + map(o).keySet());
        boolean roles = false;
        for (Object o : list(snap.get("conns"))) if (String.valueOf(map(o).get("role")).startsWith("giám sát")) roles = true;
        check(roles, "phải thấy vai trò giám sát");

        // --- Nhịp 1 lần/giây ---
        mon.clear();
        long t1 = Json.num(mon.await("monitor", m -> true, 2500), "ts", 0);
        long t2 = Json.num(mon.await("monitor", m -> true, 2500), "ts", 0);
        long t3 = Json.num(mon.await("monitor", m -> true, 2500), "ts", 0);
        check(t2 - t1 >= 700 && t2 - t1 <= 1400 && t3 - t2 >= 700 && t3 - t2 <= 1400, "nhịp cập nhật phải ~1s: " + (t2 - t1) + ", " + (t3 - t2));

        // --- Không phụ thuộc khoá ChatService: giữ khoá 2.5s, giám sát vẫn gửi đều ---
        mon.clear();
        Thread holder = new Thread(() -> {
            synchronized (srv3.chat) { // chính khoá mà mọi phương thức nghiệp vụ dùng
                try { Thread.sleep(2500); } catch (InterruptedException ignored) { }
            }
        });
        holder.start();
        Thread.sleep(100);
        mon.await("monitor", m -> true, 1500);
        mon.await("monitor", m -> true, 1500);
        check(holder.isAlive(), "khoá chat phải vẫn đang bị giữ khi nhận snapshot");
        holder.join();
    }

    static void testSeen() throws Exception {
        final String s = cus3Sid;
        cus3.send("type", "msg", "text", "Tin A", "cid", "seen-a");
        cus3.send("type", "msg", "text", "Tin B", "cid", "seen-b");
        long idA = Json.num(msgOf(b1.await("message", m -> "Tin A".equals(msgOf(m).get("text")), 3000)), "id", 0);
        long idB = Json.num(msgOf(b1.await("message", m -> "Tin B".equals(msgOf(m).get("text")), 3000)), "id", 0);
        check(idB > idA, "id phải tăng");

        // Nhân viên báo đã xem đến B -> khách nhận "seen"
        b1.send("type", "seen", "sessionId", s, "upTo", idB);
        cus3.await("seen", m -> "agent".equals(m.get("by")) && Json.num(m, "upTo", 0) == idB, 3000);
        // Giảm xuống A: bị bỏ qua (không gửi gì cho khách)
        b1.send("type", "seen", "sessionId", s, "upTo", idA);
        cus3.expectNone("seen", m -> Json.num(m, "upTo", 0) == idA, 500);
        // id không tồn tại / sai kiểu -> lỗi
        b1.send("type", "seen", "sessionId", s, "upTo", idB + 1000);
        b1.await("error", m -> String.valueOf(m.get("message")).contains("không hợp lệ"), 3000);
        b1.send("type", "seen", "sessionId", s, "upTo", "abc");
        b1.await("error", m -> String.valueOf(m.get("message")).contains("không hợp lệ"), 3000);
        // Nhân viên khác, giám sát, người chưa đăng nhập -> bị từ chối
        Client b2 = Client.connect("nv2-srv3");
        b2.send("type", "agent_login", "username", "nv2", "password", "matkhau2");
        b2.await("login_ok", m -> true, 5000);
        b2.send("type", "seen", "sessionId", s, "upTo", idB);
        b2.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
        mon.send("type", "seen", "sessionId", s, "upTo", idB);
        mon.await("error", m -> String.valueOf(m.get("message")).contains("giám sát"), 3000);
        Client anon = Client.connect("ẩn danh");
        anon.send("type", "seen", "sessionId", s, "upTo", 1);
        anon.await("error");
        cus3.expectNone("seen", m -> true, 300);

        // Khách xem tin trả lời của nhân viên -> nhân viên nhận "seen"
        b1.send("type", "msg", "sessionId", s, "text", "Trả lời C");
        long idC = Json.num(msgOf(cus3.await("message", m -> "Trả lời C".equals(msgOf(m).get("text")), 3000)), "id", 0);
        cus3.send("type", "seen", "upTo", idC);
        b1.await("seen", m -> s.equals(m.get("sessionId")) && "customer".equals(m.get("by")) && Json.num(m, "upTo", 0) == idC, 3000);

        // Kết nối lại: cả hai phía nhận lại đúng mốc đã xem
        cus3.abort();
        Client c2 = Client.connect("khách-seen-lại");
        c2.send("type", "resume", "token", cus3Token);
        Map<String, Object> st = map(c2.await("state").get("session"));
        check(Json.num(st, "seenByAgent", -1) == idB && Json.num(st, "seenByCustomer", -1) == idC, "khách kết nối lại sai mốc đã xem: " + st.get("seenByAgent") + "/" + st.get("seenByCustomer"));
        b1.abort();
        Client b1b = Client.connect("nv1-seen-lại");
        b1b.send("type", "resume", "token", b1Token);
        Map<String, Object> lk = b1b.await("login_ok");
        boolean found = false;
        for (Object o : list(lk.get("sessions"))) {
            Map<String, Object> ss = map(o);
            if (s.equals(ss.get("id"))) {
                found = true;
                check(Json.num(ss, "seenByCustomer", -1) == idC && Json.num(ss, "seenByAgent", -1) == idB, "nhân viên kết nối lại sai mốc đã xem");
            }
        }
        check(found, "nhân viên phải nhận lại phiên");

        // Khởi động lại server: mốc đã xem còn nguyên; file phiên định dạng CŨ (không có trường seen) vẫn đọc được
        srv3.stop();
        Thread.sleep(300);
        String oldJson = "{\"id\":\"old12345\",\"customerToken\":\"tok-phien-cu\",\"customerName\":\"Khách bản cũ\","
                + "\"issue\":\"Phiên tạo từ bản trước\",\"agent\":null,\"status\":\"ENDED\",\"createdAt\":1700000000000,"
                + "\"endedAt\":1700000100000,\"rating\":4,\"ratingComment\":\"\",\"messages\":[{\"id\":1,\"from\":\"customer\","
                + "\"name\":\"Khách bản cũ\",\"text\":\"Tin từ bản cũ\",\"ts\":1700000000500,\"cid\":null}]}";
        Files.write(data3.resolve("sessions").resolve("old12345.json"), oldJson.getBytes(StandardCharsets.UTF_8));
        srv3 = Main.start(0, data3, Paths.get("web"), 2000, 300);
        port = srv3.web.getPort();
        Client c3 = Client.connect("khách-sau-restart");
        c3.send("type", "resume", "token", cus3Token);
        st = map(c3.await("state").get("session"));
        check(Json.num(st, "seenByAgent", -1) == idB && Json.num(st, "seenByCustomer", -1) == idC, "mốc đã xem phải được lưu ra file");
        Client old = Client.connect("khách-file-cũ");
        old.send("type", "resume", "token", "tok-phien-cu");
        st = map(old.await("state").get("session"));
        check("ended".equals(st.get("status")) && Json.num(st, "rating", 0) == 4, "file cũ phải đọc được");
        check(Json.num(st, "seenByAgent", -1) == 0 && Json.num(st, "seenByCustomer", -1) == 0, "file cũ: mốc đã xem mặc định 0");
        check(list(st.get("messages")).size() == 1, "file cũ phải còn 1 tin");
    }

    static Client login(String label, String user, String pass) throws Exception {
        Client c = Client.connect(label);
        c.send("type", "agent_login", "username", user, "password", pass);
        c.await("login_ok", m -> true, 5000);
        return c;
    }

    static void join(int i) throws Exception {
        cust[i] = Client.connect("khách" + (i + 1));
        cust[i].send("type", "customer_join", "name", "Khách " + (i + 1) + " Nguyễn Thị Hoà", "issue", "Vấn đề số " + (i + 1) + " – lỗi thanh toán");
        Map<String, Object> j = cust[i].await("joined");
        sid[i] = (String) map(j.get("session")).get("id");
        token[i] = (String) j.get("token");
    }

    static int indexOfSid(String s) {
        for (int i = 0; i < sid.length; i++) if (s.equals(sid[i])) return i;
        return -1;
    }

    public static void main(String[] args) throws Exception {
        Log.quiet = !Boolean.getBoolean("verbose");
        Path data = Files.createTempDirectory("chattest");
        Main.Running srv = Main.start(0, data, Paths.get("web"), 2000); // thời gian chờ NV rút còn 2s cho test nhanh
        port = srv.web.getPort();
        System.out.println("Server test chạy ở cổng " + port + ", data: " + data);

        // ---------- 1 ----------
        test("1. 2 nhân viên + 7 khách: 6 được phân, khách 7 chờ, được phân khi có phiên kết thúc", () -> {
            a1 = login("nv1", "nv1", "matkhau1");
            a2 = login("nv2", "nv2", "matkhau2");
            for (int i = 0; i < 7; i++) {
                join(i);
                if (i < 6) cust[i].await("status", m -> "active".equals(m.get("status")), 3000);
                else cust[i].await("status", m -> "waiting".equals(m.get("status")) && Json.num(m, "position", 0) == 1, 3000);
            }
            for (int k = 0; k < 3; k++) {
                agentOf.put((String) map(a1.await("session_start").get("session")).get("id"), a1);
                agentOf.put((String) map(a2.await("session_start").get("session")).get("id"), a2);
            }
            for (int i = 0; i < 6; i++) check(agentOf.containsKey(sid[i]), "khách " + (i + 1) + " chưa được phân");
            check(!agentOf.containsKey(sid[6]), "khách 7 không được phân khi đã đủ 6");
            cust[6].expectNone("status", m -> "active".equals(m.get("status")), 400);
            a1.expectNone("session_start", m -> true, 0);

            // nv1 kết thúc 1 phiên -> khách 7 được phân cho nv1
            String endSid = null;
            for (int i = 0; i < 6; i++) if (agentOf.get(sid[i]) == a1) { endSid = sid[i]; break; }
            final String es = endSid;
            a1.send("type", "end_session", "sessionId", es);
            a1.await("session_ended", m -> es.equals(m.get("sessionId")), 3000);
            cust[indexOfSid(es)].await("status", m -> "ended".equals(m.get("status")), 3000);
            cust[6].await("status", m -> "active".equals(m.get("status")) && NV1.equals(m.get("agentName")), 3000);
            a1.await("session_start", m -> sid[6].equals(map(m.get("session")).get("id")), 3000);
            agentOf.remove(es);
            agentOf.put(sid[6], a1);
        });

        // ---------- 2 ----------
        test("2. Tin nhắn hai chiều đúng người, đúng thứ tự, tiếng Việt + emoji; kiểm tra quyền", () -> {
            int k = -1, other = -1;
            for (int i = 0; i < 7; i++) {
                if (agentOf.get(sid[i]) == a2 && k < 0) k = i;
                else if (agentOf.get(sid[i]) == a1 && other < 0) other = i;
            }
            t2Index = k;
            final String s = sid[k];
            String[] texts = {"Xin chào 👋", "Tôi muốn đổi trả sản phẩm — mã ĐH: 12345",
                    "Tiếng Việt: ăâđêôơư ẮẰẲẴẶ ỹỷỵ 🙏🏻👨‍👩‍👧", "Dòng 1\nDòng 2 \"ngoặc\" \\ <script>", "5 😀😃😄"};
            for (int t = 0; t < texts.length; t++) cust[k].send("type", "msg", "text", texts[t], "cid", "c2-" + t);
            for (String t : texts) {
                Map<String, Object> ev = a2.await("message", m -> s.equals(m.get("sessionId")) && "customer".equals(msgOf(m).get("from")), 3000);
                check(t.equals(msgOf(ev).get("text")), "sai thứ tự/nội dung: mong '" + t + "' nhận '" + msgOf(ev).get("text") + "'");
            }
            String[] replies = {"Dạ em chào anh/chị ạ 😊", "Em đã kiểm tra đơn hàng ĐH12345 ✅", "Cảm ơn anh/chị 🙇"};
            for (String r : replies) a2.send("type", "msg", "sessionId", s, "text", r);
            for (String r : replies) {
                Map<String, Object> ev = cust[k].await("message", m -> "agent".equals(msgOf(m).get("from")), 3000);
                check(r.equals(msgOf(ev).get("text")), "khách nhận sai: " + msgOf(ev).get("text"));
            }
            a1.expectNone("message", m -> s.equals(m.get("sessionId")), 300);
            cust[other].expectNone("message", m -> "agent".equals(msgOf(m).get("from")) || "customer".equals(msgOf(m).get("from")), 0);

            // Nhân viên 1 cố gửi vào phiên của nhân viên 2 -> bị từ chối
            a1.send("type", "msg", "sessionId", s, "text", "chen ngang");
            a1.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
            cust[k].expectNone("message", m -> "chen ngang".equals(msgOf(m).get("text")), 300);
            // Khách gọi lệnh của nhân viên -> bị từ chối
            cust[k].send("type", "transfer", "sessionId", s, "to", "nv1");
            cust[k].await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
            // Khách cố gửi vào phiên khác -> server bỏ qua sessionId, tin chỉ vào phiên của chính khách
            cust[k].send("type", "msg", "sessionId", sid[other], "text", "gửi nhầm phiên");
            a1.expectNone("message", m -> "gửi nhầm phiên".equals(msgOf(m).get("text")), 300);
            a2.await("message", m -> s.equals(m.get("sessionId")) && "gửi nhầm phiên".equals(msgOf(m).get("text")), 3000);
            // "đang gõ" được chuyển đúng người
            cust[k].send("type", "typing", "typing", true);
            a2.await("typing", m -> s.equals(m.get("sessionId")) && Boolean.TRUE.equals(m.get("typing")), 3000);
        });

        // ---------- 3 ----------
        test("3. Ngắt kết nối đột ngột rồi kết nối lại: lịch sử đủ, không mất, không trùng", () -> {
            int r = -1;
            for (int i = 0; i < 7; i++) if (agentOf.get(sid[i]) == a1) { r = i; break; }
            final String s = sid[r];
            cust[r].send("type", "msg", "text", "Trước khi mất mạng 📶", "cid", "r-1");
            a1.await("message", m -> s.equals(m.get("sessionId")) && "Trước khi mất mạng 📶".equals(msgOf(m).get("text")), 3000);
            cust[r].abort(); // ngắt TCP đột ngột, không gửi close frame
            a1.await("presence", m -> s.equals(m.get("sessionId")) && Boolean.FALSE.equals(m.get("online")), 3000);
            a1.send("type", "msg", "sessionId", s, "text", "NV gửi lúc khách offline #1");
            a1.send("type", "msg", "sessionId", s, "text", "NV gửi lúc khách offline #2");
            a1.await("message", m -> "NV gửi lúc khách offline #2".equals(msgOf(m).get("text")), 3000);

            Client again = Client.connect("khách" + (r + 1) + "-lại");
            again.send("type", "resume", "token", token[r]);
            Map<String, Object> st = map(again.await("state").get("session"));
            check("active".equals(st.get("status")), "phiên phải còn active");
            List<Object> msgs = list(st.get("messages"));
            Set<Long> ids = new HashSet<>();
            long prev = 0;
            Map<String, Integer> count = new HashMap<>();
            for (Object o : msgs) {
                Map<String, Object> m = map(o);
                long id = Json.num(m, "id", 0);
                check(id > prev && ids.add(id), "id tin không tăng dần/trùng");
                prev = id;
                count.merge((String) m.get("text"), 1, Integer::sum);
            }
            for (String t : new String[]{"Trước khi mất mạng 📶", "NV gửi lúc khách offline #1", "NV gửi lúc khách offline #2"})
                check(Integer.valueOf(1).equals(count.get(t)), "tin '" + t + "' xuất hiện " + count.get(t) + " lần");
            a1.await("presence", m -> s.equals(m.get("sessionId")) && Boolean.TRUE.equals(m.get("online")), 3000);

            // Client gửi lại tin cũ (cùng cid) như khi chưa nhận được xác nhận -> server không lưu trùng
            again.send("type", "msg", "text", "Trước khi mất mạng 📶", "cid", "r-1");
            again.send("type", "msg", "text", "Tin mới sau khi kết nối lại", "cid", "r-2");
            a1.await("message", m -> "Tin mới sau khi kết nối lại".equals(msgOf(m).get("text")), 3000);
            a1.expectNone("message", m -> "Trước khi mất mạng 📶".equals(msgOf(m).get("text")), 300);
            cust[r] = again;
        });

        // ---------- 4 ----------
        test("4. Chuyển khách giữa 2 nhân viên", () -> {
            // nv2 kết thúc 1 phiên để có chỗ trống
            String freeSid = null;
            for (int i = 0; i < 7; i++) if (agentOf.get(sid[i]) == a2) freeSid = sid[i];
            final String fs = freeSid;
            a2.send("type", "end_session", "sessionId", fs);
            a2.await("session_ended", m -> fs.equals(m.get("sessionId")), 3000);
            agentOf.remove(fs);

            int t = -1;
            for (int i = 0; i < 7; i++) if (agentOf.get(sid[i]) == a1) { t = i; break; }
            final String s = sid[t];
            a1.send("type", "transfer", "sessionId", s, "to", "nv2");
            a1.await("session_removed", m -> s.equals(m.get("sessionId")), 3000);
            Map<String, Object> started = map(a2.await("session_start", m -> s.equals(map(m.get("session")).get("id")), 3000).get("session"));
            check(!list(started.get("messages")).isEmpty(), "nv2 phải nhận lịch sử");
            cust[t].await("status", m -> "active".equals(m.get("status")) && NV2.equals(m.get("agentName")), 3000);
            agentOf.put(s, a2);

            cust[t].send("type", "msg", "text", "Sau khi chuyển");
            a2.await("message", m -> s.equals(m.get("sessionId")) && "Sau khi chuyển".equals(msgOf(m).get("text")), 3000);
            a1.expectNone("message", m -> "Sau khi chuyển".equals(msgOf(m).get("text")), 300);
            a1.send("type", "msg", "sessionId", s, "text", "nv1 không còn quyền");
            a1.await("error", m -> true, 3000);

            // nv2 đã đủ 3 khách -> chuyển tiếp phải bị từ chối
            int u = -1;
            for (int i = 0; i < 7; i++) if (agentOf.get(sid[i]) == a1) { u = i; break; }
            a1.send("type", "transfer", "sessionId", sid[u], "to", "nv2");
            a1.await("error", m -> String.valueOf(m.get("message")).contains("đủ"), 3000);
        });

        // ---------- 5 ----------
        test("5. Nhân viên mất kết nối quá hạn -> khách của họ lên ĐẦU hàng đợi, đăng nhập lại thì nhận lại", () -> {
            join(7); // nv1 đang 2/3 -> khách 8 vào nv1
            cust[7].await("status", m -> "active".equals(m.get("status")) && NV1.equals(m.get("agentName")), 3000);
            agentOf.put(sid[7], a1);
            join(8); // cả 2 đủ -> khách 9 chờ ở vị trí 1
            cust[8].await("status", m -> "waiting".equals(m.get("status")) && Json.num(m, "position", 0) == 1, 3000);

            List<Integer> mine = new ArrayList<>();
            for (int i = 0; i < 9; i++) if (agentOf.get(sid[i]) == a1) mine.add(i);
            check(mine.size() == 3, "nv1 phải có 3 khách, có " + mine.size());
            a1.abort(); // rớt mạng đột ngột
            for (int i : mine) cust[i].await("presence", m -> Boolean.FALSE.equals(m.get("online")), 3000);
            for (int i : mine) cust[i].clear();
            // Trong thời gian chờ (2s ở chế độ test) khách vẫn được giữ
            cust[mine.get(0)].expectNone("status", m -> "waiting".equals(m.get("status")), 1000);
            // Quá hạn -> 3 khách lên đầu, khách 9 lùi xuống vị trí 4
            for (int i : mine) cust[i].await("status", m -> "waiting".equals(m.get("status")) && Json.num(m, "position", 0) <= 3, 5000);
            cust[8].await("status", m -> "waiting".equals(m.get("status")) && Json.num(m, "position", 0) == 4, 3000);
            cust[8].clear();
            for (int i : mine) cust[i].clear();

            a1 = login("nv1-lại", "nv1", "matkhau1");
            for (int i : mine) cust[i].await("status", m -> "active".equals(m.get("status")) && NV1.equals(m.get("agentName")), 3000);
            cust[8].await("status", m -> "waiting".equals(m.get("status")) && Json.num(m, "position", 0) == 1, 3000);
        });

        // ---------- 6 ----------
        test("6. Đăng nhập sai, JSON hỏng, frame sai/quá lớn không làm sập server", () -> {
            Client bad = Client.connect("kẻ xấu");
            bad.send("type", "agent_login", "username", "nv1", "password", "sai-mat-khau");
            bad.await("login_error");
            bad.send("type", "agent_login", "username", "khong-ton-tai", "password", "x");
            bad.await("login_error");
            bad.sendRaw("{abc");
            bad.await("error", m -> String.valueOf(m.get("message")).contains("JSON"), 3000);
            bad.sendRaw("[1,2,3]");
            bad.await("error");
            bad.sendRaw("{\"type\":");
            bad.await("error");
            bad.sendRaw("{}");
            bad.await("error");
            bad.send("type", "lenh_la");
            bad.await("error");
            bad.send("type", "msg", "text", "chưa đăng nhập");
            bad.await("error");
            bad.send("type", "transfer", "sessionId", sid[0], "to", "nv2");
            bad.await("error");
            StringBuilder nest = new StringBuilder();
            for (int i = 0; i < 200; i++) nest.append('[');
            bad.sendRaw(nest.toString());
            bad.await("error");
            // Tin quá dài
            char[] longText = new char[2001];
            Arrays.fill(longText, 'a');
            cust[8].send("type", "msg", "text", new String(longText));
            cust[8].await("error", m -> String.valueOf(m.get("message")).contains("dài"), 3000);
            // Sai mật khẩu 5 lần -> bị ngắt
            for (int i = 0; i < 3; i++) bad.send("type", "agent_login", "username", "nv1", "password", "sai");
            long end = System.currentTimeMillis() + 3000;
            while (!bad.closed && System.currentTimeMillis() < end) Thread.sleep(50);
            check(bad.closed, "sai 5 lần phải bị ngắt");

            try (Raw r = new Raw().handshake()) { // frame khai báo 1 MB -> 1009, server không cấp phát
                r.out.write(new byte[]{(byte) 0x81, (byte) (0x80 | 127), 0, 0, 0, 0, 0, 0x10, 0, 0});
                r.out.flush();
                check(r.readCloseCode() == 1009, "frame quá lớn phải bị đóng 1009");
            }
            try (Raw r = new Raw().handshake()) { // frame không mask -> 1002
                r.frame(true, 1, "{\"type\":\"ping\"}".getBytes(StandardCharsets.UTF_8), false);
                check(r.readCloseCode() == 1002, "frame không mask phải bị đóng 1002");
            }
            try (Raw r = new Raw().handshake()) { // UTF-8 sai -> 1007
                r.frame(true, 1, new byte[]{(byte) 0xC3, (byte) 0x28}, true);
                check(r.readCloseCode() == 1007, "UTF-8 sai phải bị đóng 1007");
            }
            try (Raw r = new Raw().handshake()) { // frame nhị phân -> 1003
                r.frame(true, 2, new byte[]{1, 2, 3}, true);
                check(r.readCloseCode() == 1003, "binary phải bị đóng 1003");
            }
            try (Raw r = new Raw().handshake()) {
                // Phân mảnh: 1 message chia 3 frame, chen 1 PING ở giữa -> nhận PONG và trả lời message
                byte[] whole = "{\"type\":\"ping\"}".getBytes(StandardCharsets.UTF_8);
                r.frame(false, 1, Arrays.copyOfRange(whole, 0, 5), true);
                r.frame(true, 9, "hi".getBytes(StandardCharsets.UTF_8), true);
                r.frame(false, 0, Arrays.copyOfRange(whole, 5, 10), true);
                r.frame(true, 0, Arrays.copyOfRange(whole, 10, whole.length), true);
                Object[] f1 = r.read();
                check((Integer) f1[0] == 0xA && "hi".equals(new String((byte[]) f1[1], StandardCharsets.UTF_8)), "phải nhận PONG 'hi'");
                Object[] f2 = r.read();
                check((Integer) f2[0] == 1 && new String((byte[]) f2[1], StandardCharsets.UTF_8).contains("pong"), "phải nhận pong JSON sau khi ghép mảnh");
                // Độ dài 16 bit (300 byte) và 64 bit (đúng 65536 byte = giới hạn)
                for (int size : new int[]{300, 65536}) {
                    String pad = "{\"type\":\"ping\",\"pad\":\"";
                    char[] fill = new char[size - pad.length() - 2];
                    Arrays.fill(fill, 'x');
                    byte[] p = (pad + new String(fill) + "\"}").getBytes(StandardCharsets.UTF_8);
                    check(p.length == size, "kích thước test sai");
                    r.frame(true, 1, p, true);
                    Object[] f = r.read();
                    check((Integer) f[0] == 1 && new String((byte[]) f[1], StandardCharsets.UTF_8).contains("pong"), "frame " + size + " byte phải được xử lý");
                }
                // Close chủ động từ client -> server đáp close cùng mã
                r.frame(true, 8, new byte[]{0x03, (byte) 0xE8}, true);
                check(r.readCloseCode() == 1000, "server phải đáp close 1000");
            }
            try (Raw r = new Raw()) { // path traversal
                String resp = r.http("GET /../data/agents.json HTTP/1.1\r\nHost: x\r\n\r\n");
                check(resp.startsWith("HTTP/1.1 403"), "traversal phải bị chặn: " + resp.split("\r\n")[0]);
            }
            try (Raw r = new Raw()) {
                String resp = r.http("GET /%2e%2e/%2e%2e/etc/passwd HTTP/1.1\r\nHost: x\r\n\r\n");
                check(resp.startsWith("HTTP/1.1 403"), "traversal mã hoá phải bị chặn: " + resp.split("\r\n")[0]);
            }
            try (Raw r = new Raw()) { // rác thay vì HTTP
                r.out.write("XYZ\r\n\r\n".getBytes(StandardCharsets.UTF_8));
                r.out.flush();
                r.in.read();
            }
            try (Raw r = new Raw()) {
                String resp = r.http("GET /agent.html HTTP/1.1\r\nHost: x\r\n\r\n");
                check(resp.startsWith("HTTP/1.1 200") && resp.contains("Nhân viên"), "phải phục vụ được agent.html");
            }
            // Server vẫn sống: khách mới vào được, nhân viên vẫn chat được
            join(9);
            cust[9].await("status", m -> "waiting".equals(m.get("status")), 3000);
            int k = -1;
            for (int i = 0; i < 9; i++) if (agentOf.get(sid[i]) == a2) { k = i; break; }
            final String s = sid[k];
            a2.send("type", "msg", "sessionId", s, "text", "Server vẫn ổn 👍");
            cust[k].await("message", m -> "Server vẫn ổn 👍".equals(msgOf(m).get("text")), 3000);
        });

        // ---------- 7 ----------
        test("7. Đánh giá + lưu file: khởi động lại server vẫn còn lịch sử và đánh giá", () -> {
            int k = -1;
            for (int i = 0; i < 9; i++) if (agentOf.get(sid[i]) == a2) { k = i; break; }
            final int kk = k;
            cust[k].send("type", "rate", "stars", 5);
            cust[k].await("error", m -> true, 3000); // chưa kết thúc thì không được đánh giá
            cust[k].send("type", "end_session");
            cust[k].await("status", m -> "ended".equals(m.get("status")), 3000);
            cust[k].send("type", "rate", "stars", 9);
            cust[k].await("error", m -> true, 3000);
            cust[k].send("type", "rate", "stars", 5, "comment", "Rất nhiệt tình 👍");
            cust[k].await("rated", m -> Json.num(m, "stars", 0) == 5, 3000);
            int msgCount;
            {
                Client c = Client.connect("đếm");
                c.send("type", "resume", "token", token[kk]);
                msgCount = list(map(c.await("state").get("session")).get("messages")).size();
            }
            srv.stop();
            Thread.sleep(300);
            Main.Running srv2 = Main.start(0, data, Paths.get("web"), 2000);
            port = srv2.web.getPort();
            try {
                Client c = Client.connect("sau-khởi-động-lại");
                c.send("type", "resume", "token", token[kk]);
                Map<String, Object> st = map(c.await("state").get("session"));
                check("ended".equals(st.get("status")), "phiên phải ở trạng thái ended");
                check(Json.num(st, "rating", 0) == 5, "đánh giá phải còn");
                check(list(st.get("messages")).size() == msgCount, "số tin phải bằng " + msgCount);
                String ratings = new String(Files.readAllBytes(data.resolve("ratings.log")), StandardCharsets.UTF_8);
                check(ratings.contains("Rất nhiệt tình 👍"), "ratings.log phải có đánh giá");
                // Khách tiếng Việt từ test 2 cũng phải còn lịch sử
                Client c2 = Client.connect("khách-test2");
                c2.send("type", "resume", "token", token[t2Index]);
                String hist = Json.stringify(c2.await("state"));
                check(hist.contains("Tiếng Việt: ăâđêôơư ẮẰẲẴẶ ỹỷỵ 🙏🏻👨‍👩‍👧"), "lịch sử tiếng Việt/emoji phải còn nguyên sau khởi động lại");
                Client c3 = Client.connect("nv-sau-restart");
                c3.send("type", "agent_login", "username", "nv2", "password", "matkhau2");
                c3.await("login_ok");
            } finally {
                srv2.stop();
            }
        });

        // Từ đây dùng server thứ 3: thư mục dữ liệu mới, PING mỗi 300 ms để đo RTT nhanh
        data3 = Files.createTempDirectory("chattest3");
        srv3 = Main.start(0, data3, Paths.get("web"), 2000, 300);
        port = srv3.web.getPort();

        // ---------- 8 ----------
        test("8. Trang giám sát: quyền xem, không tính là nhân viên, RTT, không lộ dữ liệu, 1 lần/giây, không giữ khoá chat", ChatTest::testMonitor);

        // ---------- 9 ----------
        test("9. Đã gửi / đã xem: quyền, chỉ tăng, kết nối lại vẫn đúng, lưu file, đọc được file phiên cũ", ChatTest::testSeen);

        srv3.stop();

        // ---------- 10 ----------
        test("10. Công cụ thử tải: server riêng + dữ liệu tạm, đo độ trễ, không mất tin, không đụng data/", () -> {
            Path realAgents = Paths.get("data", "agents.json");
            String before = Files.exists(realAgents) ? new String(Files.readAllBytes(realAgents), StandardCharsets.UTF_8) : null;
            LoadTest.Result r = LoadTest.runLevel(12, 3, 2, false);
            check(r.agents == 3 && r.customers == 9, "12 kết nối phải là 3 nhân viên + 9 khách");
            check(r.errors == 0 && r.lost == 0, "không được có lỗi/mất tin: lỗi=" + r.errors + " mất=" + r.lost);
            check(r.received > 0 && r.received == r.sent, "số nhận phải bằng số gửi: " + r.received + "/" + r.sent);
            check(r.p50Ms > 0 && r.p50Ms <= r.p95Ms && r.p95Ms <= r.p99Ms, "phân vị sai");
            String after = Files.exists(realAgents) ? new String(Files.readAllBytes(realAgents), StandardCharsets.UTF_8) : null;
            check(java.util.Objects.equals(before, after), "thử tải không được sửa data/");
        });

        System.out.println();
        System.out.println("========== KẾT QUẢ ==========");
        for (String line : report) System.out.println(line);
        System.out.println("Tổng: " + passed + " đạt, " + failed + " trượt");
        System.exit(failed == 0 ? 0 : 1);
    }
}
