package chat;

import chat.security.SecurityConfig;
import chat.util.Json;
import chat.util.Log;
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
        Object[] read() throws IOException {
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
        ChatApp srv = new ChatApp(0, data, Paths.get("web"), 2000); // thời gian chờ NV rút còn 2s cho test nhanh
        srv.start();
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
            ChatApp srv2 = new ChatApp(0, data, Paths.get("web"), 2000);
            srv2.start();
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

        // ---------- 8, 9, 10: bảo mật (server riêng, thời gian rút ngắn) ----------
        SecurityConfig sec = new SecurityConfig();
        sec.customerTokenTtlMs = 1000;
        sec.loginBlockMs = 1500;
        Path data3 = Files.createTempDirectory("chattest-sec");
        ChatApp srv3 = new ChatApp(0, data3, Paths.get("web"), 2000, sec);
        srv3.start();
        port = srv3.web.getPort();

        test("8. Token khách: hết hạn thì không vào lại được, bấm Thoát thì mất hiệu lực ngay", () -> {
            join(0);
            cust[0].abort();
            Thread.sleep(300);
            Client again = Client.connect("còn hạn");
            again.send("type", "resume", "token", token[0]);
            again.await("state");
            again.expectNone("resume_failed", m -> true, 1200); // đang mở trang thì không bị đá ra
            again.abort();
            Thread.sleep(1500);
            Client late = Client.connect("hết hạn");
            late.send("type", "resume", "token", token[0]);
            late.await("resume_failed");
            late.expectNone("state", m -> true, 0);

            Client nv = login("nv1", "nv1", "matkhau1");
            join(1);
            nv.await("session_start", m -> sid[1].equals(map(m.get("session")).get("id")), 3000);
            cust[1].send("type", "leave");
            cust[1].await("left");
            nv.await("session_ended", m -> sid[1].equals(m.get("sessionId")), 3000);
            cust[1].send("type", "msg", "text", "vẫn gửi được?");
            cust[1].await("error");
            Client thief = Client.connect("người sau");
            thief.send("type", "resume", "token", token[1]);
            thief.await("resume_failed");
            nv.send("type", "logout");
            nv.await("logged_out");
        });

        test("9. Dò mật khẩu: nối lại vẫn bị chặn, tài khoản khác không ảnh hưởng, hết giờ thì vào được", () -> {
            // 8 kết nối thử SONG SONG: tối đa 5 lượt được kiểm tra mật khẩu
            Client[] bots = new Client[8];
            for (int i = 0; i < bots.length; i++) bots[i] = Client.connect("bot" + i);
            for (Client b : bots) b.send("type", "agent_login", "username", "nv1", "password", "sai");
            for (Client b : bots) b.await("login_error", m -> true, 5000);
            Client real = Client.connect("nối lại");
            real.send("type", "agent_login", "username", "nv1", "password", "matkhau1");
            real.await("login_error", m -> String.valueOf(m.get("message")).contains("thử lại sau"), 3000);
            login("nv2", "nv2", "matkhau2");
            Thread.sleep(1700);
            real.send("type", "agent_login", "username", "nv1", "password", "matkhau1");
            real.await("login_ok", m -> true, 5000);
        });

        test("10. Gửi quá nhanh: bị chặn, gửi tiếp thì bị ngắt, người khác vẫn chat bình thường", () -> {
            join(2);
            join(3);
            for (int i = 0; i < 40; i++) cust[2].send("type", "msg", "text", "spam " + i);
            cust[2].await("rate_limited");
            Thread.sleep(300);
            int got = 0;
            synchronized (cust[2].inbox) {
                for (Map<String, Object> m : cust[2].inbox)
                    if ("message".equals(m.get("type")) && "customer".equals(msgOf(m).get("from"))) got++;
            }
            check(got >= 20 && got <= 25, "chỉ khoảng 20 tin được nhận, thực tế " + got);
            check(!cust[2].closed, "mới vượt ít thì chưa ngắt");
            cust[3].send("type", "msg", "text", "tôi vẫn chat được");
            cust[3].await("message", m -> "tôi vẫn chat được".equals(msgOf(m).get("text")), 3000);
            try {
                for (int i = 0; i < 200 && !cust[2].closed; i++) cust[2].send("type", "msg", "text", "spam tiếp " + i);
            } catch (RuntimeException e) { /* server đã ngắt giữa chừng */ }
            long end = System.currentTimeMillis() + 3000;
            while (!cust[2].closed && System.currentTimeMillis() < end) Thread.sleep(50);
            check(cust[2].closed, "spam tiếp thì phải bị ngắt");
        });
        srv3.stop();

        System.out.println();
        System.out.println("========== KẾT QUẢ ==========");
        for (String line : report) System.out.println(line);
        System.out.println("Tổng: " + passed + " đạt, " + failed + " trượt");
        System.exit(failed == 0 ? 0 : 1);
    }
}
