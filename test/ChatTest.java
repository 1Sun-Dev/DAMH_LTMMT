import configs.Config;
import utils.Json;
import utils.Log;
import java.io.ByteArrayOutputStream;
import java.io.File;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import models.Database;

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

    /** Tìm một kết nối trong số liệu giám sát, theo cổng phía client. */
    static Map<String, Object> connByPort(Map<String, Object> snapshot, int clientPort) {
        for (Object row : list(snapshot.get("connections"))) {
            if (String.valueOf(map(row).get("remote")).endsWith(":" + clientPort)) return map(row);
        }
        return null;
    }

    static String fileText(Path file) throws IOException {
        return Files.exists(file) ? new String(Files.readAllBytes(file), StandardCharsets.UTF_8) : null;
    }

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
        enter(c, user, pass);
        c.await("login_ok", m -> true, 5000);
        return c;
    }

    /** Đăng nhập lấy token, rồi dùng token để vào, giống trang /login chuyển sang trang chat. */
    static void enter(Client c, String username, String password) {
        c.send("type", "login", "username", username, "password", password);
        resumeSignedIn(c);
    }

    static String resumeSignedIn(Client c) {
        String token = (String) c.await("signed_in", m -> true, 5000).get("token");
        c.send("type", "resume", "token", token);
        return token;
    }

    static void join(int i) throws Exception {
        cust[i] = Client.connect("khách" + (i + 1));
        token[i] = register(cust[i], "Khách " + (i + 1) + " Nguyễn Thị Hoà");
        cust[i].send("type", "customer_join", "issue", "Vấn đề số " + (i + 1) + " – lỗi thanh toán");
        Map<String, Object> j = cust[i].await("joined");
        sid[i] = (String) map(j.get("session")).get("id");
        cust[i].await("message", m -> "customer".equals(msgOf(m).get("from")), 3000); // vấn đề của chính khách này
    }

    static Client joinDepartment(String name, String department) throws Exception {
        Client c = Client.connect(name);
        joinToken(c, department);
        return c;
    }

    /** Vào hàng đợi của một phòng, trả về token để kết nối lại. */
    static String joinToken(Client c, String department) {
        String token = register(c, c.label);
        c.send("type", "customer_join", "issue", "thử", "department", department);
        c.await("joined");
        return token;
    }

    static int accounts;
    static final String CUSTOMER_PASSWORD = "matkhau-khach";

    /** Đăng ký một tài khoản khách mới, trả về token. Tên đăng nhập là "khach_<số thứ tự>". */
    static String register(Client c, String name) {
        accounts++;
        c.send("type", "register", "username", "khach_" + accounts, "name", name, "password", CUSTOMER_PASSWORD);
        String token = resumeSignedIn(c);
        c.await("customer_ok");
        return token;
    }

    static Map<String, Object> customerLogin(Client c, String username, String password) {
        enter(c, username, password);
        return c.await("customer_ok", m -> true, 5000);
    }

    // ----- Gửi ảnh/video qua HTTP -----

    static final HttpClient HTTP = HttpClient.newHttpClient();

    /** POST /upload như trình duyệt: token ở header Authorization, loại file ở Content-Type. */
    static java.net.http.HttpResponse<String> upload(String token, String sessionId, String mime, byte[] body, String cid) throws Exception {
        java.net.http.HttpRequest.Builder request = java.net.http.HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/upload?session=" + sessionId))
                .header("Content-Type", mime)
                .POST(java.net.http.HttpRequest.BodyPublishers.ofByteArray(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (cid != null) request.header("X-Client-Id", cid);
        return HTTP.send(request.build(), java.net.http.HttpResponse.BodyHandlers.ofString());
    }

    /** POST /avatar: đổi ảnh đại diện. */
    static java.net.http.HttpResponse<String> uploadAvatar(String token, String mime, byte[] body) throws Exception {
        java.net.http.HttpRequest.Builder request = java.net.http.HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/avatar"))
                .header("Content-Type", mime)
                .POST(java.net.http.HttpRequest.BodyPublishers.ofByteArray(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return HTTP.send(request.build(), java.net.http.HttpResponse.BodyHandlers.ofString());
    }

    static java.net.http.HttpResponse<byte[]> download(String token, String fileId) throws Exception {
        java.net.http.HttpRequest.Builder request = java.net.http.HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/files/" + fileId)).GET();
        if (token != null) request.header("Authorization", "Bearer " + token);
        return HTTP.send(request.build(), java.net.http.HttpResponse.BodyHandlers.ofByteArray());
    }

    /** File giả có đúng "chữ ký" đầu file của loại đó, phần sau là byte bất kỳ. */
    static byte[] fakeFile(int size, int... head) {
        byte[] data = new byte[size];
        for (int i = 0; i < size; i++) data[i] = (byte) (i * 7);
        for (int i = 0; i < head.length; i++) data[i] = (byte) head[i];
        return data;
    }

    static byte[] fakePng(int size) { return fakeFile(size, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A); }

    static byte[] fakeMp4(int size) { return fakeFile(size, 0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm'); }

    /** Đăng nhập nhân viên, trả về nguyên tin login_ok (bàn làm việc). */
    static Object loginTokenDesk(Client c, String username, String password) {
        c.send("type", "login", "username", username, "password", password);
        resumeSignedIn(c);
        return c.await("login_ok", m -> true, 5000);
    }

    static String loginToken(Client c, String username, String password) {
        c.send("type", "login", "username", username, "password", password);
        String token = resumeSignedIn(c);
        c.await("login_ok", m -> true, 5000);
        return token;
    }

    static int indexOfSid(String s) {
        for (int i = 0; i < sid.length; i++) if (s.equals(sid[i])) return i;
        return -1;
    }

    /** Bật một server riêng cho một test. Các hàm login, joinDepartment... sau đó sẽ nối vào server này. */
    static ChatApp startServer(Path dir) throws Exception {
        ChatApp server = new ChatApp(0, dir, Paths.get("web-dist"));
        server.start();
        port = server.getPort();
        return server;
    }

    static Object errorOf(Client c) { return c.await("error").get("message"); }

    public static void main(String[] args) throws Exception {
        Log.quiet = !Boolean.getBoolean("verbose");
        Path data = Files.createTempDirectory("chattest");
        Config.agentGraceMs = 2000; // rút còn 2s cho test nhanh
        ChatApp srv = new ChatApp(0, data, Paths.get("web-dist"));
        srv.start();
        port = srv.getPort();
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
            // Khách cố gửi vào phiên của người khác -> bị từ chối, không ai nhận được tin
            cust[k].send("type", "msg", "sessionId", sid[other], "text", "gửi nhầm phiên");
            a1.expectNone("message", m -> "gửi nhầm phiên".equals(msgOf(m).get("text")), 300);
            cust[k].await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
            a2.expectNone("message", m -> "gửi nhầm phiên".equals(msgOf(m).get("text")), 0);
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
            bad.send("type", "login", "username", "nv1", "password", "sai-mat-khau");
            bad.await("login_error");
            bad.send("type", "login", "username", "khong-ton-tai", "password", "x");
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
            for (int i = 0; i < 3; i++) bad.send("type", "login", "username", "nv1", "password", "sai");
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
                String resp = r.http("GET /../data/db.json HTTP/1.1\r\nHost: x\r\n\r\n");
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
                String resp = r.http("GET /agent HTTP/1.1\r\nHost: x\r\n\r\n");
                check(resp.startsWith("HTTP/1.1 200") && resp.contains("id=\"root\""), "/agent phải trả index.html");
            }
            try (Raw r = new Raw()) {
                String resp = r.http("GET /assets/khong-co.js HTTP/1.1\r\nHost: x\r\n\r\n");
                check(resp.startsWith("HTTP/1.1 404"), "file không có thật vẫn phải báo 404");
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
            ChatApp srv2 = new ChatApp(0, data, Paths.get("web-dist"));
            srv2.start();
            port = srv2.getPort();
            try {
                Client c = Client.connect("sau-khởi-động-lại");
                c.send("type", "resume", "token", token[kk]);
                Map<String, Object> st = map(c.await("state").get("session"));
                check("ended".equals(st.get("status")), "phiên phải ở trạng thái ended");
                check(Json.num(st, "rating", 0) == 5, "đánh giá phải còn");
                check(list(st.get("messages")).size() == msgCount, "số tin phải bằng " + msgCount);
                String ratings = new String(Files.readAllBytes(data.resolve("db.json")), StandardCharsets.UTF_8);
                check(ratings.contains("Rất nhiệt tình 👍"), "db.json phải có đánh giá");
                // Khách tiếng Việt từ test 2 cũng phải còn lịch sử
                Client c2 = Client.connect("khách-test2");
                c2.send("type", "resume", "token", token[t2Index]);
                String hist = Json.stringify(c2.await("state"));
                check(hist.contains("Tiếng Việt: ăâđêôơư ẮẰẲẴẶ ỹỷỵ 🙏🏻👨‍👩‍👧"), "lịch sử tiếng Việt/emoji phải còn nguyên sau khởi động lại");
                Client c3 = Client.connect("nv-sau-restart");
                enter(c3, "nv2", "matkhau2");
                c3.await("login_ok");
            } finally {
                srv2.stop();
            }
        });

        // ---------- 8, 9, 10: bảo mật (server riêng, thời gian rút ngắn) ----------
        Config.customerTokenMs = 1000;
        Config.loginBlockMs = 1500;
        Path data3 = Files.createTempDirectory("chattest-sec");
        ChatApp srv3 = new ChatApp(0, data3, Paths.get("web-dist"));
        srv3.start();
        port = srv3.getPort();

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
            for (Client b : bots) b.send("type", "login", "username", "nv1", "password", "sai");
            for (Client b : bots) b.await("login_error", m -> true, 5000);
            Client real = Client.connect("nối lại");
            real.send("type", "login", "username", "nv1", "password", "matkhau1");
            real.await("login_error", m -> String.valueOf(m.get("message")).contains("thử lại sau"), 3000);
            login("nv2", "nv2", "matkhau2");
            Thread.sleep(1700);
            enter(real, "nv1", "matkhau1");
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
            check(got >= 18 && got <= 25, "chỉ khoảng 20 tin được nhận, thực tế " + got);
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

        // ---------- 11 -> 16: role và phòng ban (server riêng) ----------
        Config.customerTokenMs = 60_000;
        Config.customerGraceMs = 1500;
        Path data4 = Files.createTempDirectory("chattest-role");
        ChatApp srv4 = new ChatApp(0, data4, Paths.get("web-dist"));
        srv4.start();
        port = srv4.getPort();

        test("11. Phòng ban: mỗi phòng một hàng đợi, nhân viên không thấy khách phòng khác", () -> {
            Client nv1 = login("nv1", "nv1", "matkhau1");
            Client ql = login("ql1", "ql1", "matkhauql1");
            Client kt1 = joinDepartment("kỹ thuật 1", "ky-thuat");
            Client kt2 = joinDepartment("kỹ thuật 2", "ky-thuat");
            Client tt = joinDepartment("thanh toán 1", "thanh-toan");
            // Mỗi phòng đếm số riêng
            kt2.await("status", m -> Json.num(m, "position", 0) == 2 && Boolean.FALSE.equals(m.get("deptOnline")), 3000);
            tt.await("status", m -> Json.num(m, "position", 0) == 1 && "Thanh toán".equals(m.get("departmentName")), 3000);
            ql.await("queue", m -> list(m.get("items")).size() == 3, 3000);
            nv1.expectNone("queue", m -> !list(m.get("items")).isEmpty(), 300);
            nv1.expectNone("session_start", m -> true, 0);

            Client nv3 = login("nv3", "nv3", "matkhau3");
            kt1.await("status", m -> "active".equals(m.get("status")) && "Lê Minh Châu".equals(m.get("agentName")), 3000);
            kt2.await("status", m -> "active".equals(m.get("status")), 3000);
            tt.expectNone("status", m -> "active".equals(m.get("status")), 200);

            Client form = Client.connect("đang chọn phòng");
            form.send("type", "departments");
            List<Object> items = list(form.await("departments").get("items"));
            check(items.size() == 5, "phải có 5 phòng ban");
            check(Boolean.TRUE.equals(map(items.get(1)).get("online")), "Kỹ thuật đang có người trực");
            check(Boolean.FALSE.equals(map(items.get(2)).get("online")), "Thanh toán chưa có ai trực");
            form.send("type", "customer_join", "issue", "B", "department", "khong-co");
            form.await("error", m -> String.valueOf(m.get("message")).contains("chưa đăng nhập"), 3000);
            register(form, "A");
            form.send("type", "customer_join", "issue", "B", "department", "khong-co");
            form.await("error", m -> String.valueOf(m.get("message")).contains("Phòng ban"), 3000);
            form.send("type", "customer_join", "issue", "B"); // không gửi phòng -> Tư vấn
            check("tu-van".equals(map(form.await("joined").get("session")).get("department")), "mặc định là Tư vấn");
            for (Client c : new Client[]{kt1, kt2, tt, form}) c.send("type", "leave");
            for (Client c : new Client[]{kt1, kt2, tt, form}) c.await("left");
            for (Client c : new Client[]{nv1, nv3, ql}) c.send("type", "logout");
            for (Client c : new Client[]{nv1, nv3, ql}) c.await("logged_out");
        });

        test("12. Chuyển phòng: khách lên đầu hàng phòng mới, phòng không ai trực thì từ chối", () -> {
            Client nv1 = login("nv1", "nv1", "matkhau1");
            Client nv3 = login("nv3", "nv3", "matkhau3");
            Client[] busy = new Client[3];
            for (int i = 0; i < 3; i++) {
                busy[i] = joinDepartment("bận " + i, "ky-thuat");
                nv3.await("session_start");
            }
            Client first = joinDepartment("chờ trước", "ky-thuat");
            Client wrong = joinDepartment("chọn nhầm", "tu-van");
            String id = (String) map(nv1.await("session_start").get("session")).get("id");

            nv1.send("type", "transfer", "sessionId", id, "toDepartment", "khieu-nai");
            nv1.await("error", m -> String.valueOf(m.get("message")).contains("chưa có ai"), 3000);
            nv1.send("type", "transfer", "sessionId", id, "toDepartment", "tu-van");
            nv1.await("error");
            nv1.send("type", "transfer", "sessionId", id, "to", "ql1");
            nv1.await("error");
            nv1.send("type", "transfer", "sessionId", id, "toDepartment", "ky-thuat");
            nv1.await("session_removed", m -> id.equals(m.get("sessionId")), 3000);
            wrong.await("status", m -> "ky-thuat".equals(m.get("department")) && Json.num(m, "position", 0) == 1, 3000);
            first.await("status", m -> Json.num(m, "position", 0) == 2, 3000);

            busy[0].send("type", "leave");
            nv3.await("session_start", m -> id.equals(map(m.get("session")).get("id")), 3000);
            for (Client c : new Client[]{busy[1], busy[2], first, wrong}) c.send("type", "leave");
            for (Client c : new Client[]{busy[1], busy[2], first, wrong}) c.await("left");
            nv1.send("type", "logout");
            nv3.send("type", "logout");
            nv1.await("logged_out");
            nv3.await("logged_out");
        });

        test("13. Lời nhắn: chỉ phòng đó và quản lý thấy, xử lý xong thì hết", () -> {
            Client guest = joinDepartment("để lại lời nhắn", "bao-hanh");
            guest.send("type", "rate", "stars", 5);
            guest.await("error");
            guest.send("type", "leave_note", "contact", "  ", "text", "gọi lại giúp em");
            guest.await("error", m -> String.valueOf(m.get("message")).contains("liên hệ"), 3000);
            guest.send("type", "leave_note", "contact", "0900 000 000", "text", "gọi lại giúp em");
            guest.await("note_saved");
            guest.await("status", m -> "ended".equals(m.get("status")) && "note".equals(m.get("endReason"))
                    && Boolean.FALSE.equals(m.get("canRate")), 3000);
            guest.send("type", "rate", "stars", 5); // chưa gặp nhân viên nào thì không chấm sao
            guest.await("error");
            guest.send("type", "leave_note", "contact", "x", "text", "gửi lần hai");
            guest.await("error");

            Client nv1 = login("nv1", "nv1", "matkhau1");
            Client nv5 = login("nv5", "nv5", "matkhau5");
            Client ql = login("ql1", "ql1", "matkhauql1");
            check(list(nv1.await("notes").get("items")).isEmpty(), "nv1 không được thấy lời nhắn phòng Bảo hành");
            check(list(ql.await("notes").get("items")).size() == 1, "quản lý phải thấy");
            Map<String, Object> note = map(list(nv5.await("notes").get("items")).get(0));
            check("0900 000 000".equals(note.get("contact")), "sai cách liên hệ");

            nv1.send("type", "note_done", "noteId", note.get("id"));
            nv1.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
            nv5.send("type", "note_done", "noteId", note.get("id"));
            nv5.await("notes", m -> list(m.get("items")).isEmpty(), 3000);
            for (Client c : new Client[]{nv1, nv5, ql}) c.send("type", "logout");
            for (Client c : new Client[]{nv1, nv5, ql}) c.await("logged_out");
        });

        test("14. Khách bỏ hàng đợi: vắng lâu thì bị loại, vắng ngắn thì giữ chỗ, không chiếm suất nhân viên", () -> {
            Client gone = Client.connect("bỏ đi");
            String goneToken = joinToken(gone, "khieu-nai");
            Client blink = Client.connect("chập mạng");
            String blinkToken = joinToken(blink, "khieu-nai");
            Client stay = joinDepartment("ở lại", "khieu-nai");
            stay.await("status", m -> Json.num(m, "position", 0) == 3, 3000);
            gone.abort();
            blink.abort();
            Thread.sleep(300);

            // Nhân viên vào trực lúc hai người kia đang mất mạng: chỉ nhận người còn ở lại
            Client nv6 = login("nv6", "nv6", "matkhau6");
            nv6.await("session_start", m -> "ở lại".equals(map(m.get("session")).get("customerName")), 3000);
            nv6.expectNone("session_start", m -> true, 200);
            Client back = Client.connect("chập mạng - quay lại");
            back.send("type", "resume", "token", blinkToken);
            back.await("status", m -> "active".equals(m.get("status")), 3000);

            Thread.sleep(2700);
            Client late = Client.connect("bỏ đi - quay lại muộn");
            late.send("type", "resume", "token", goneToken);
            Map<String, Object> state = map(late.await("state").get("session"));
            check("ended".equals(state.get("status")) && "abandoned".equals(state.get("endReason")), "phải bị loại khỏi hàng: " + state);
            for (Client c : new Client[]{late, back, stay}) c.send("type", "leave");
            for (Client c : new Client[]{late, back, stay}) c.await("left");
            nv6.send("type", "logout");
            nv6.await("logged_out");
        });

        test("15. Quản lý: thêm và khóa nhân viên, xem điểm; role khác gọi thì bị từ chối", () -> {
            Client nv2 = login("nv2", "nv2", "matkhau2");
            Client guest = joinDepartment("khách của nv2", "tu-van");
            String id = (String) map(nv2.await("session_start").get("session")).get("id");
            for (Client c : new Client[]{nv2, guest}) {
                // Tự xưng role trong tin gửi lên cũng vô ích
                c.send("type", "agent_create", "role", "manager", "username", "hacker", "name", "H", "password", "12345678", "department", "tu-van");
                c.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
                c.send("type", "agent_set_disabled", "username", "nv1", "disabled", true);
                c.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
            }

            Client ql = login("ql1", "ql1", "matkhauql1");
            ql.send("type", "msg", "sessionId", id, "text", "quản lý chen ngang");
            ql.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
            ql.send("type", "agent_create", "username", "nv7", "name", "Mới", "password", "ngan", "department", "tu-van");
            ql.await("error", m -> String.valueOf(m.get("message")).contains("Mật khẩu"), 3000);
            ql.send("type", "agent_create", "username", "nv1", "name", "Trùng", "password", "matkhau-dai", "department", "tu-van");
            ql.await("error", m -> String.valueOf(m.get("message")).contains("tồn tại"), 3000);
            ql.send("type", "agent_create", "username", "nv7", "name", "Mới", "password", "matkhau-dai", "department", "tu-van");
            ql.await("agent_saved", m -> "nv7".equals(m.get("username")), 3000);
            ql.send("type", "agent_set_disabled", "username", "ql1", "disabled", true);
            ql.await("error");

            // Khóa nv2: bị đá ra ngay, khách về hàng đợi rồi sang nv7
            ql.send("type", "agent_set_disabled", "username", "nv2", "disabled", true);
            ql.await("agent_saved", m -> "nv2".equals(m.get("username")), 3000);
            nv2.await("logged_out");
            guest.await("status", m -> "waiting".equals(m.get("status")), 3000);
            Client again = Client.connect("nv2 thử lại");
            again.send("type", "login", "username", "nv2", "password", "matkhau2");
            again.await("login_error", m -> String.valueOf(m.get("message")).contains("khóa"), 3000);
            Client nv7 = login("nv7", "nv7", "matkhau-dai");
            guest.await("status", m -> "active".equals(m.get("status")) && "Mới".equals(m.get("agentName")), 3000);
            nv7.expectNone("agents", m -> Json.stringify(m).contains("ratingAvg") || Json.stringify(m).contains("nv2"), 200);

            guest.send("type", "end_session");
            guest.await("status", m -> Boolean.TRUE.equals(m.get("canRate")), 3000);
            guest.send("type", "rate", "stars", 4);
            guest.await("rated");
            ql.await("agents", m -> Json.stringify(m).contains("\"ratingAvg\":4.0"), 3000);

            ql.send("type", "agent_set_disabled", "username", "nv2", "disabled", false);
            ql.await("agent_saved", m -> "nv2".equals(m.get("username")), 3000);
            login("nv2 mở lại", "nv2", "matkhau2").abort();
        });

        test("16. Khởi động lại: tài khoản, điểm, hàng đợi từng phòng còn đủ; dữ liệu bản cũ vẫn dùng được", () -> {
            Client waiting = Client.connect("chờ qua đêm");
            String waitingToken = joinToken(waiting, "thanh-toan");
            srv4.stop();
            ChatApp srv5 = new ChatApp(0, data4, Paths.get("web-dist"));
            srv5.start();
            port = srv5.getPort();
            Client back = Client.connect("quay lại");
            back.send("type", "resume", "token", waitingToken);
            Map<String, Object> state = map(back.await("state").get("session"));
            check("thanh-toan".equals(state.get("department")) && Json.num(state, "position", 0) == 1, "mất chỗ sau khởi động lại: " + state);
            login("nv7", "nv7", "matkhau-dai");
            Client ql = login("ql1", "ql1", "matkhauql1");
            ql.await("agents", m -> Json.stringify(m).contains("\"ratingAvg\":4.0"), 3000);
            srv5.stop();

            // agents.json và phiên chat của bản chưa có role, phòng ban
            Path old = Files.createTempDirectory("chattest-old");
            Files.createDirectories(old.resolve("sessions"));
            String hash = utils.PasswordUtil.hash("mat-khau-rieng");
            String agents = Json.stringify(Arrays.asList(Json.obj("username", "nv1", "name", "Cũ", "password", hash)));
            Files.write(old.resolve("agents.json"), agents.getBytes(StandardCharsets.UTF_8));
            String session = Json.stringify(Json.obj("id", "cu123456", "customerToken", "token-cu", "tokenExpiresAt", System.currentTimeMillis() + 60_000,
                    "customerName", "Khách cũ", "issue", "x", "agent", null, "status", "WAITING", "createdAt", System.currentTimeMillis(),
                    "endedAt", 0, "rating", 0, "ratingComment", "", "messages", new ArrayList<>()));
            Files.write(old.resolve("sessions/cu123456.json"), session.getBytes(StandardCharsets.UTF_8));
            ChatApp srv6 = new ChatApp(0, old, Paths.get("web-dist"));
            srv6.start();
            port = srv6.getPort();
            Client oldGuest = Client.connect("khách cũ");
            oldGuest.send("type", "resume", "token", "token-cu");
            oldGuest.await("resume_failed"); // bản cũ khách không có tài khoản, giờ phải đăng ký
            Client oldAgent = login("nv1 giữ mật khẩu cũ", "nv1", "mat-khau-rieng");
            joinToken(oldGuest, "tu-van");
            oldGuest.await("status", m -> "active".equals(m.get("status")) && "Cũ".equals(m.get("agentName")), 3000);
            oldAgent.expectNone("session_start", m -> "Khách cũ".equals(map(m.get("session")).get("customerName")), 0);
            login("ql1", "ql1", "matkhauql1");
            srv6.stop();
            check(fileText(old.resolve("db.json")).contains("cu123456"), "phiên cũ phải được gom vào db.json");
            check(fileText(old.resolve("agents.json")).equals(agents), "file cũ phải để nguyên");
        });

        // ---------- 17, 18: tài khoản khách và chuẩn hóa dữ liệu (server riêng) ----------
        Config.loginBlockMs = 60_000;
        Path data7 = Files.createTempDirectory("chattest-account");
        ChatApp srv7 = new ChatApp(0, data7, Paths.get("web-dist"));
        srv7.start();
        port = srv7.getPort();

        test("17. Tài khoản khách: phải đăng nhập mới chat, đổi máy vẫn vào tiếp, không xem được chat người khác", () -> {
            // Hai khách demo có sẵn ngay lần chạy đầu
            Client demo = Client.connect("khách demo");
            check("Lan".equals(customerLogin(demo, "khach1", "matkhau1").get("name")), "khach1 phải là Lan");
            Client demo2 = Client.connect("khách demo 2");
            check("Minh".equals(customerLogin(demo2, "khach2", "matkhau2").get("name")), "khach2 phải là Minh");

            Client lan = Client.connect("Lan");
            for (String type : new String[]{"customer_join", "msg", "end_session", "leave", "rate", "leave_note"}) {
                lan.send("type", type, "issue", "x", "text", "x", "contact", "x", "stars", 5);
                lan.await("error", m -> String.valueOf(m.get("message")).contains("chưa đăng nhập"), 3000);
            }
            lan.send("type", "register", "username", "lan", "name", "Lan", "password", "mat-khau-lan");
            resumeSignedIn(lan);
            Map<String, Object> ok = lan.await("customer_ok", m -> true, 5000);
            check(Boolean.FALSE.equals(ok.get("hasSession")), "mới đăng ký thì chưa có cuộc chat");
            lan.send("type", "msg", "text", "chưa vào hàng");
            lan.await("error", m -> String.valueOf(m.get("message")).contains("chưa vào cuộc chat"), 3000);
            lan.send("type", "customer_join", "issue", "máy hỏng", "name", "Tên giả", "department", "ky-thuat");
            Map<String, Object> joined = map(lan.await("joined").get("session"));
            check("Lan".equals(joined.get("name")), "tên phải lấy từ tài khoản");
            lan.send("type", "customer_join", "issue", "mở thêm cuộc nữa", "department", "ky-thuat");
            lan.await("error", m -> String.valueOf(m.get("message")).contains("chưa kết thúc"), 3000);

            // Trùng tên thì không đăng ký được, kể cả trùng với nhân viên
            Client other = Client.connect("người khác");
            for (String taken : new String[]{"LAN", "nv1"}) {
                other.send("type", "register", "username", taken, "name", "Giả", "password", "mat-khau-khac");
                other.await("error", m -> String.valueOf(m.get("message")).contains("tồn tại"), 3000);
            }
            other.send("type", "login", "username", "lan", "password", "sai");
            other.await("login_error", m -> true, 5000);

            // Một form cho mọi vai trò: server tự nhận ra, không tin role do client khai
            other.send("type", "login", "username", "nv1", "password", "matkhau1", "role", "manager");
            check("agent".equals(other.await("signed_in", m -> true, 5000).get("role")), "nv1 phải là nhân viên");
            other.send("type", "login", "username", "ql1", "password", "matkhauql1");
            check("manager".equals(other.await("signed_in", m -> true, 5000).get("role")), "ql1 phải là quản lý");
            other.send("type", "login", "username", "khach1", "password", "matkhau1");
            check("customer".equals(other.await("signed_in", m -> true, 5000).get("role")), "khach1 phải là khách");
            Client ql = login("quản lý", "ql1", "matkhauql1");
            ql.send("type", "agent_create", "username", "lan", "name", "Lan", "password", "matkhau-dai", "department", "tu-van");
            ql.await("error", m -> String.valueOf(m.get("message")).contains("tồn tại"), 3000);
            ql.abort();

            // Người khác đăng nhập tài khoản của mình, cố gửi vào cuộc chat của Lan
            register(other, "Minh");
            other.send("type", "msg", "sessionId", joined.get("id"), "text", "chen ngang");
            other.await("error");
            other.expectNone("state", m -> true, 0);

            // Lan sang máy khác: vào tiếp đúng cuộc chat, máy cũ bị thoát và token cũ hết dùng
            Client phone = Client.connect("điện thoại của Lan");
            Map<String, Object> onPhone = customerLogin(phone, " Lan ", "mat-khau-lan");
            check(Boolean.TRUE.equals(onPhone.get("hasSession")), "phải còn cuộc chat");
            check(joined.get("id").equals(map(phone.await("state").get("session")).get("id")), "phải đúng cuộc chat cũ");
            Client oldTab = Client.connect("máy cũ");
            oldTab.send("type", "resume", "token", ok.get("token"));
            oldTab.await("resume_failed");

            // Kết thúc rồi thì mở được cuộc mới, thoát rồi đăng nhập lại thì bắt đầu từ đầu
            phone.send("type", "end_session");
            phone.await("status", m -> "ended".equals(m.get("status")) && Boolean.FALSE.equals(m.get("canRate")), 3000);
            phone.send("type", "customer_join", "issue", "việc khác", "department", "ky-thuat");
            check(!joined.get("id").equals(map(phone.await("joined").get("session")).get("id")), "phải là cuộc chat mới");
            phone.send("type", "leave");
            phone.await("left");
            check(Boolean.FALSE.equals(customerLogin(phone, "lan", "mat-khau-lan").get("hasSession")), "đã thoát thì không còn cuộc cũ");

            Client bot = Client.connect("dò mật khẩu");
            for (int i = 0; i < 5; i++) {
                bot.send("type", "login", "username", "lan", "password", "sai" + i);
                bot.await("login_error", m -> true, 5000);
            }
            Client again = Client.connect("nối lại");
            again.send("type", "login", "username", "lan", "password", "mat-khau-lan");
            again.await("login_error", m -> String.valueOf(m.get("message")).contains("thử lại sau"), 3000);

            Thread.sleep(1000); // chờ ghi xong db.json
            String saved = new String(Files.readAllBytes(data7.resolve("db.json")), StandardCharsets.UTF_8);
            check(saved.contains("\"lan\"") && !saved.contains("mat-khau-lan"), "mật khẩu phải được băm trước khi lưu");
        });

        test("18. Chuẩn hóa dữ liệu ở controller: cắt khoảng trắng, gộp dấu tiếng Việt, chặn dữ liệu sai", () -> {
            Client c = Client.connect("nhập lộn xộn");
            String[][] wrong = {
                {"ab", "Tên", "matkhau-dai", "Tên đăng nhập"},
                {"có dấu", "Tên", "matkhau-dai", "Tên đăng nhập"},
                {"hople", "   ", "matkhau-dai", "họ tên"},
                {"hople", "x".repeat(51), "matkhau-dai", "họ tên"},
                {"hople", "Tên", "ngan", "Mật khẩu"},
            };
            for (String[] row : wrong) {
                c.send("type", "register", "username", row[0], "name", row[1], "password", row[2]);
                c.await("error", m -> String.valueOf(m.get("message")).contains(row[3]), 3000);
            }
            c.send("type", "register", "username", 123, "name", true); // sai kiểu dữ liệu
            c.await("error");

            // "ế" gõ kiểu tách dấu, tên có khoảng trắng thừa, xuống dòng và ký tự ẩn
            String typed = "  Lê   Thị\n Hi" + "e\u0302\u0301" + "u\u0000 ";
            c.send("type", "register", "username", "  Hieu.LE ", "name", typed, "password", "matkhau-dai");
            resumeSignedIn(c);
            Map<String, Object> ok = c.await("customer_ok", m -> true, 5000);
            check("hieu.le".equals(ok.get("username")), "tên đăng nhập phải về chữ thường: " + ok);
            check("Lê Thị Hi\u1ebfu".equals(ok.get("name")), "tên phải gọn lại: " + ok);

            c.send("type", "customer_join", "issue", " \u0007 ");
            c.await("error", m -> String.valueOf(m.get("message")).contains("vấn đề"), 3000);
            c.send("type", "customer_join", "issue", "  dòng 1\r\ndòng 2  ", "department", " ky-thuat ");
            Map<String, Object> session = map(c.await("joined").get("session"));
            check("dòng 1\ndòng 2".equals(session.get("issue")), "vấn đề phải giữ xuống dòng: " + session);
            c.await("message", m -> "customer".equals(msgOf(m).get("from")) && "dòng 1\ndòng 2".equals(msgOf(m).get("text")), 3000); // vấn đề là tin đầu tiên của khách
            c.send("type", "msg", "text", " \u200d👨\u200d👩\u200d👧 xin chào \u0000 ", "cid", "n-1");
            c.await("message", m -> "\u200d👨\u200d👩\u200d👧 xin chào".equals(msgOf(m).get("text")), 3000);
            c.send("type", "msg", "text", "a".repeat(2001));
            c.await("error", m -> String.valueOf(m.get("message")).contains("quá dài"), 3000);
        });
        srv7.stop();

        // ---------- 19: chia khách cho người rảnh hơn (server riêng) ----------
        Path data8 = Files.createTempDirectory("chattest-freer");
        ChatApp srv8 = new ChatApp(0, data8, Paths.get("web-dist"));
        srv8.start();
        port = srv8.getPort();

        test("19. Chia khách: bằng số khách thì ai lâu chưa nhắn hơn được nhận, người off thì khách sang người on", () -> {
            Client an = login("An", "nv1", "matkhau1");
            Client binh = login("Bình", "nv2", "matkhau2");
            Client a = joinDepartment("khách A", "tu-van");
            String idA = (String) map(an.await("session_start").get("session")).get("id");
            Thread.sleep(20);
            Client b = joinDepartment("khách B", "tu-van"); // An đã có 1 khách nên về Bình
            binh.await("session_start");

            // Bình nhận khách sau An, nhưng An mới là người nhắn gần đây nhất
            Thread.sleep(20);
            an.send("type", "msg", "sessionId", idA, "text", "An vừa nhắn");
            a.await("message", m -> "An vừa nhắn".equals(msgOf(m).get("text")), 3000);
            for (Client c : new Client[]{a, b}) c.send("type", "end_session");
            for (Client c : new Client[]{a, b}) c.await("status", m -> "ended".equals(m.get("status")), 3000);
            Client c1 = joinDepartment("khách C", "tu-van");
            binh.await("session_start", m -> "khách C".equals(map(m.get("session")).get("customerName")), 3000);

            // Bình nhận xong thì tới lượt An, dù Bình chưa kịp nhắn gì
            c1.send("type", "end_session");
            c1.await("status", m -> "ended".equals(m.get("status")), 3000);
            Client d = joinDepartment("khách D", "tu-van");
            an.await("session_start", m -> "khách D".equals(map(m.get("session")).get("customerName")), 3000);

            // An rớt mạng quá hạn chờ thì khách D sang Bình
            an.abort();
            binh.await("session_start", m -> "khách D".equals(map(m.get("session")).get("customerName")), 6000);
            d.await("status", m -> "active".equals(m.get("status")) && "Trần Thị Bình".equals(m.get("agentName")), 3000);
        });

        test("20. Quản lý xem chat và giao khách: đúng quyền, đúng giới hạn, nhân viên thường không làm được", () -> {
            // Bình đang giữ khách D từ test trước. An vào lại, quản lý vào xem.
            Client binh = login("Bình", "nv2", "matkhau2");
            Client an = login("An", "nv1", "matkhau1");
            Client ql = login("ql1", "ql1", "matkhauql1");
            Client e = joinDepartment("khách E", "tu-van"); // Bình đã có 1 khách nên về An
            String idE = (String) map(an.await("session_start").get("session")).get("id");
            Map<String, Object> list = ql.await("active_chats", m -> Json.stringify(m).contains(idE), 3000);
            check(Json.stringify(list).contains("Nguyễn Văn An"), "phải thấy khách đang ở với ai: " + list);
            check(!Json.stringify(list).contains("messages"), "danh sách không được kèm tin nhắn");

            // Nhân viên và khách tự gửi lệnh của quản lý thì bị chặn
            for (Client c : new Client[]{binh, e}) {
                for (String type : new String[]{"chat_watch", "chat_unwatch", "chat_assign"}) {
                    c.send("type", type, "sessionId", idE, "to", "nv2");
                    c.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
                }
            }
            binh.expectNone("active_chats", m -> true, 100);

            // Chưa mở xem thì không nhận tin, mở xem thì có lịch sử và tin mới, thôi xem thì hết nhận
            e.send("type", "msg", "text", "tin trước khi xem", "cid", "e-1");
            an.await("message", m -> "tin trước khi xem".equals(msgOf(m).get("text")), 3000);
            ql.expectNone("message", m -> true, 100);
            ql.send("type", "chat_watch", "sessionId", idE);
            check(Json.stringify(ql.await("chat_view")).contains("tin trước khi xem"), "phải có lịch sử");
            an.send("type", "msg", "sessionId", idE, "text", "An trả lời");
            ql.await("message", m -> "An trả lời".equals(msgOf(m).get("text")), 3000);
            ql.send("type", "msg", "sessionId", idE, "text", "quản lý chen vào");
            ql.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);

            // Không giao được cho người off, quản lý, chính người đang giữ, phiên không có thật
            String[][] wrong = {{idE, "nv3", "offline"}, {idE, "ql1", "không hợp lệ"}, {idE, "nv1", "không hợp lệ"}, {"khong-co", "nv2", "không còn"}};
            for (String[] row : wrong) {
                ql.send("type", "chat_assign", "sessionId", row[0], "to", row[1]);
                ql.await("error", m -> String.valueOf(m.get("message")).contains(row[2]), 3000);
            }

            // Giao cho Bình: An mất khách và biết lý do, Bình có đủ lịch sử, khách được báo
            ql.send("type", "chat_assign", "sessionId", idE, "to", "nv2");
            an.await("session_removed", m -> String.valueOf(m.get("reason")).contains("Quản lý đã giao cho Trần Thị Bình"), 3000);
            Map<String, Object> start = binh.await("session_start", m -> idE.equals(map(m.get("session")).get("id")), 3000);
            check(Json.stringify(start).contains("An trả lời"), "Bình phải thấy lịch sử");
            e.await("status", m -> "Trần Thị Bình".equals(m.get("agentName")), 3000);
            an.send("type", "msg", "sessionId", idE, "text", "An còn nhắn");
            an.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);

            // Bình đủ 3 khách thì không giao thêm được
            Client f = joinDepartment("khách F", "tu-van");
            String idF = (String) map(an.await("session_start").get("session")).get("id");
            ql.send("type", "chat_assign", "sessionId", idF, "to", "nv2");
            binh.await("session_start", m -> idF.equals(map(m.get("session")).get("id")), 3000);
            joinDepartment("khách G", "tu-van");
            String idG = (String) map(an.await("session_start").get("session")).get("id");
            ql.send("type", "chat_assign", "sessionId", idG, "to", "nv2");
            ql.await("error", m -> String.valueOf(m.get("message")).contains("đủ khách"), 3000);

            ql.send("type", "chat_unwatch");
            Thread.sleep(100);
            ql.clear();
            e.send("type", "msg", "text", "tin sau khi thôi xem", "cid", "e-2");
            binh.await("message", m -> "tin sau khi thôi xem".equals(msgOf(m).get("text")), 3000);
            ql.expectNone("message", m -> true, 100);

            f.send("type", "end_session");
            ql.await("active_chats", m -> !Json.stringify(m).contains(idF), 3000);
        });
        srv8.stop();

        // ---------- 21: tạm nghỉ (server riêng) ----------
        Path data9 = Files.createTempDirectory("chattest-pause");
        ChatApp srv9 = new ChatApp(0, data9, Paths.get("web-dist"));
        srv9.start();
        port = srv9.getPort();

        test("21. Tạm nghỉ: không nhận khách mới, giữ khách cũ, hết nghỉ thì nhận khách đang chờ", () -> {
            Client an = login("An", "nv1", "matkhau1");
            Client binh = login("Bình", "nv2", "matkhau2");
            Client ql = login("ql1", "ql1", "matkhauql1");
            Client a = joinDepartment("khách A", "tu-van");
            String idA = (String) map(an.await("session_start").get("session")).get("id");

            // Bình ít khách hơn nhưng đang nghỉ, nên khách mới vẫn về An
            binh.send("type", "set_paused", "paused", true);
            ql.await("agents", m -> Json.stringify(m).contains("\"paused\":true"), 3000);
            Client b = joinDepartment("khách B", "tu-van");
            String idB = (String) map(an.await("session_start").get("session")).get("id");

            // Đồng nghiệp và quản lý đều không đẩy khách cho người đang nghỉ
            an.send("type", "transfer", "sessionId", idA, "to", "nv2");
            an.await("error", m -> String.valueOf(m.get("message")).contains("tạm nghỉ"), 3000);
            ql.send("type", "chat_assign", "sessionId", idA, "to", "nv2");
            ql.await("error", m -> String.valueOf(m.get("message")).contains("tạm nghỉ"), 3000);

            // An cũng nghỉ: vẫn chat với khách cũ, khách mới phải chờ và biết phòng chưa có ai trực
            an.send("type", "set_paused", "paused", true);
            ql.await("agents", m -> Json.stringify(m).split("\"paused\":true", -1).length == 3, 3000);
            an.send("type", "msg", "sessionId", idA, "text", "An vẫn ở đây");
            a.await("message", m -> "An vẫn ở đây".equals(msgOf(m).get("text")), 3000);
            Client c = joinDepartment("khách C", "tu-van");
            c.await("status", m -> "waiting".equals(m.get("status")) && Boolean.FALSE.equals(m.get("deptOnline")), 3000);
            b.send("type", "end_session");
            an.await("session_ended", m -> idB.equals(m.get("sessionId")), 3000);
            an.expectNone("session_start", m -> true, 200);

            // Khách, quản lý không dùng được lệnh này. Rớt mạng rồi vào lại thì vẫn đang nghỉ
            for (Client other : new Client[]{a, ql}) {
                other.send("type", "set_paused", "paused", true);
                other.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
            }
            binh.abort();
            Client binh2 = login("Bình vào lại", "nv2", "matkhau2");
            binh2.expectNone("session_start", m -> true, 200);

            // Hết nghỉ thì nhận ngay khách đang chờ
            binh2.send("type", "set_paused", "paused", false);
            binh2.await("session_start", m -> "khách C".equals(map(m.get("session")).get("customerName")), 3000);
            c.await("status", m -> "active".equals(m.get("status")), 3000);

            // Đăng xuất rồi vào lại là ca mới, không còn nghỉ
            an.send("type", "logout");
            an.await("logged_out");
            Client an2 = login("An ca mới", "nv1", "matkhau1");
            joinDepartment("khách D", "tu-van");
            an2.await("session_start", m -> "khách D".equals(map(m.get("session")).get("customerName")), 3000);
        });
        srv9.stop();

        ChatApp srv10 = new ChatApp(0, Files.createTempDirectory("chat-test10"), Path.of("web-dist"));
        srv10.start();
        port = srv10.getPort();

        test("22. Khách quay lại phòng cũ thấy tin cũ, không thấy của phòng khác và của người khác", () -> {
            Client lan = joinDepartment("Lan", "tu-van");
            String lanUsername = "khach_" + accounts;
            lan.send("type", "msg", "text", "tin cũ ở tư vấn");
            lan.await("message", m -> "tin cũ ở tư vấn".equals(msgOf(m).get("text")), 3000);

            // Cuộc đang mở thì chưa phải lịch sử
            lan.send("type", "history", "department", "tu-van");
            check(list(lan.await("history").get("sessions")).isEmpty(), "cuộc đang mở không nằm trong lịch sử");

            // Sang phòng Kỹ thuật rồi quay lại Tư vấn
            lan.send("type", "end_session");
            lan.await("status", m -> "ended".equals(m.get("status")), 3000);
            lan.send("type", "customer_join", "issue", "máy hỏng", "department", "ky-thuat");
            lan.await("joined");
            lan.send("type", "history", "department", "tu-van");
            Map<String, Object> history = lan.await("history");
            check("tu-van".equals(history.get("department")), "phải trả đúng phòng đã hỏi");
            check(list(history.get("sessions")).size() == 1, "phải còn đúng một cuộc cũ");
            String text = Json.stringify(history);
            check(text.contains("tin cũ ở tư vấn"), "phải còn tin cũ");
            check(!text.contains("máy hỏng"), "không lẫn tin của phòng khác");

            // Người khác hỏi thì không có gì, kể cả khi tự khai là Lan
            Client minh = joinDepartment("Minh", "tu-van");
            minh.send("type", "history", "department", "tu-van", "username", lanUsername, "customer", lanUsername);
            check(list(minh.await("history").get("sessions")).isEmpty(), "Minh không được thấy chat của Lan");

            minh.send("type", "history", "department", "phong-la");
            minh.await("error");
            Client guest = Client.connect("chưa đăng nhập");
            guest.send("type", "history", "department", "tu-van");
            guest.await("error");
        });
        srv10.stop();

        ChatApp srv11 = new ChatApp(0, Files.createTempDirectory("chat-test11"), Path.of("web-dist"));
        srv11.start();
        port = srv11.getPort();

        test("23. Khách chat nhiều phòng cùng lúc: đổi phòng không đóng cuộc cũ, mỗi phòng một cuộc", () -> {
            Client an = login("An", "nv1", "matkhau1");
            Client kyThuat = login("Kỹ thuật", "nv3", "matkhau3");
            Client lan = Client.connect("Lan");
            String token = joinToken(lan, "tu-van");
            String first = (String) map(an.await("session_start").get("session")).get("id");
            lan.send("type", "customer_join", "issue", "máy hỏng", "department", "ky-thuat");
            String second = (String) map(lan.await("joined").get("session")).get("id");
            kyThuat.await("session_start", m -> second.equals(map(m.get("session")).get("id")), 3000);
            an.expectNone("session_ended", m -> true, 200);

            // Hai cuộc cùng mở, tin nào vào đúng cuộc đó
            lan.send("type", "msg", "sessionId", first, "text", "hỏi An");
            an.await("message", m -> "hỏi An".equals(msgOf(m).get("text")), 3000);
            lan.send("type", "msg", "sessionId", second, "text", "hỏi kỹ thuật");
            kyThuat.await("message", m -> "hỏi kỹ thuật".equals(msgOf(m).get("text")), 3000);
            an.expectNone("message", m -> "hỏi kỹ thuật".equals(msgOf(m).get("text")), 100);
            an.send("type", "msg", "sessionId", first, "text", "An trả lời");
            lan.await("message", m -> first.equals(m.get("sessionId")) && "An trả lời".equals(msgOf(m).get("text")), 3000);
            an.send("type", "typing", "sessionId", first, "typing", true);
            lan.await("typing", m -> first.equals(m.get("sessionId")), 3000);

            // Cùng một phòng thì không có cuộc thứ hai, kể cả do nhân viên chuyển sang
            lan.send("type", "customer_join", "issue", "nữa", "department", "tu-van");
            lan.await("error", m -> String.valueOf(m.get("message")).contains("chưa kết thúc"), 3000);
            an.send("type", "transfer", "sessionId", first, "toDepartment", "ky-thuat");
            an.await("error", m -> String.valueOf(m.get("message")).contains("cuộc chat khác"), 3000);
            an.send("type", "transfer", "sessionId", first, "to", "nv3");
            an.await("error", m -> String.valueOf(m.get("message")).contains("cuộc chat khác"), 3000);

            // Minh cầm mã cuộc chat của Lan cũng không làm được gì
            Client minh = Client.connect("Minh");
            register(minh, "Minh");
            for (String type : new String[]{"msg", "typing", "end_session", "rate", "leave_note"}) {
                minh.send("type", type, "sessionId", first, "text", "x", "contact", "x", "stars", 1, "typing", true);
                minh.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
            }

            // Rớt mạng: cả hai nhân viên cùng thấy, vào lại thì đủ cả hai cuộc
            lan.abort();
            an.await("presence", m -> first.equals(m.get("sessionId")) && Boolean.FALSE.equals(m.get("online")), 3000);
            kyThuat.await("presence", m -> second.equals(m.get("sessionId")) && Boolean.FALSE.equals(m.get("online")), 3000);
            Client back = Client.connect("Lan quay lại");
            back.send("type", "resume", "token", token);
            check(list(back.await("customer_ok").get("openSessions")).size() == 2, "phải còn hai cuộc đang mở");
            check(second.equals(map(back.await("state").get("session")).get("id")), "cuộc mở gần nhất phải gửi trước");
            check(first.equals(map(back.await("state").get("session")).get("id")), "phải có cả cuộc cũ");

            // Kết thúc một cuộc thì cuộc kia vẫn mở; chấm sao đúng cuộc
            back.send("type", "end_session", "sessionId", first);
            an.await("session_ended", m -> first.equals(m.get("sessionId")), 3000);
            kyThuat.expectNone("session_ended", m -> true, 200);
            back.send("type", "rate", "sessionId", first, "stars", 5);
            check(first.equals(back.await("rated").get("sessionId")), "phải chấm đúng cuộc");

            // Bấm Thoát thì đóng hết các cuộc còn mở, không giao thêm cho ai
            back.send("type", "customer_join", "issue", "quay lại", "department", "tu-van");
            String third = (String) map(back.await("joined").get("session")).get("id");
            an.await("session_start", m -> third.equals(map(m.get("session")).get("id")), 3000);
            back.send("type", "leave");
            back.await("left");
            an.await("session_ended", m -> third.equals(m.get("sessionId")), 3000);
            kyThuat.await("session_ended", m -> second.equals(m.get("sessionId")), 3000);
        });

        test("24. Cuộc chat im lặng quá lâu thì tự đóng, còn nhắn thì còn mở, khách đang chờ không bị đóng", () -> {
            long normalIdleMs = Config.idleChatMs;
            Config.idleChatMs = 2000;
            try {
                Client an = login("An", "nv1", "matkhau1");
                Client quiet = joinDepartment("im lặng", "tu-van");
                Client chatty = joinDepartment("còn nhắn", "tu-van");
                Client waiting = joinDepartment("đang chờ", "bao-hanh");
                for (int i = 0; i < 4; i++) {
                    Thread.sleep(900);
                    chatty.send("type", "msg", "text", "tin " + i);
                }
                Map<String, Object> ended = quiet.await("status", m -> "ended".equals(m.get("status")), 3000);
                check("idle".equals(ended.get("endReason")) && Boolean.TRUE.equals(ended.get("canRate")), "sai lý do đóng: " + ended);
                an.await("session_ended", m -> ended.get("sessionId").equals(m.get("sessionId")), 3000);
                chatty.expectNone("status", m -> "ended".equals(m.get("status")), 0);
                waiting.expectNone("status", m -> "ended".equals(m.get("status")), 0);
            } finally {
                Config.idleChatMs = normalIdleMs;
            }
        });
        srv11.stop();

        Path data12 = Files.createTempDirectory("chat-test12");
        ChatApp srv12 = new ChatApp(0, data12, Path.of("web-dist"));
        srv12.start();
        port = srv12.getPort();

        test("25. Đã xem: đúng người mới báo được, chỉ tăng, vào lại và bật lại server vẫn còn", () -> {
            Client an = login("An", "nv1", "matkhau1");
            Client lan = Client.connect("Lan");
            String lanToken = joinToken(lan, "tu-van");
            String s = (String) map(an.await("session_start").get("session")).get("id");
            lan.send("type", "msg", "text", "Tin A");
            lan.send("type", "msg", "text", "Tin B");
            long idA = Json.num(msgOf(an.await("message", m -> "Tin A".equals(msgOf(m).get("text")), 3000)), "id", 0);
            long idB = Json.num(msgOf(an.await("message", m -> "Tin B".equals(msgOf(m).get("text")), 3000)), "id", 0);

            // An đọc tới B thì Lan biết. Gói tới trễ mang số cũ thì bỏ qua
            an.send("type", "seen", "sessionId", s, "upTo", idB);
            lan.await("seen", m -> s.equals(m.get("sessionId")) && Json.num(m, "upTo", 0) == idB, 3000);
            an.send("type", "seen", "sessionId", s, "upTo", idA);
            lan.expectNone("seen", m -> true, 300);
            for (Object wrong : new Object[]{idB + 1000, 0, -1, "abc"}) {
                an.send("type", "seen", "sessionId", s, "upTo", wrong);
                an.await("error", m -> String.valueOf(m.get("message")).contains("không hợp lệ"), 3000);
            }

            // Người không ở trong cuộc chat thì không báo hộ được
            Client binh = login("Bình", "nv2", "matkhau2");
            Client manager = login("quản lý", "ql1", "matkhauql1");
            Client minh = Client.connect("Minh");
            register(minh, "Minh");
            for (Client other : new Client[]{binh, manager, minh}) {
                other.send("type", "seen", "sessionId", s, "upTo", idB);
                other.await("error", m -> String.valueOf(m.get("message")).contains("quyền"), 3000);
            }
            Client guest = Client.connect("chưa đăng nhập");
            guest.send("type", "seen", "sessionId", s, "upTo", idB);
            guest.await("error");

            // Chiều ngược lại: Lan đọc tin của An
            an.send("type", "msg", "sessionId", s, "text", "Trả lời C");
            long idC = Json.num(msgOf(lan.await("message", m -> "Trả lời C".equals(msgOf(m).get("text")), 3000)), "id", 0);
            lan.send("type", "seen", "sessionId", s, "upTo", idC);
            an.await("seen", m -> s.equals(m.get("sessionId")) && Json.num(m, "upTo", 0) == idC, 3000);

            // Bật lại server: mốc đã xem còn nguyên cho cả hai phía
            srv12.stop();
            Thread.sleep(300);
            ChatApp again = new ChatApp(0, data12, Path.of("web-dist"));
            again.start();
            port = again.getPort();
            Client lanBack = Client.connect("Lan quay lại");
            lanBack.send("type", "resume", "token", lanToken);
            Map<String, Object> state = map(lanBack.await("state").get("session"));
            check(Json.num(state, "seenByAgent", -1) == idB && Json.num(state, "seenByCustomer", -1) == idC, "Lan vào lại sai mốc: " + state);
            Client anBack = Client.connect("An quay lại");
            enter(anBack, "nv1", "matkhau1");
            Map<String, Object> own = map(list(anBack.await("login_ok", m -> true, 5000).get("sessions")).get(0));
            check(Json.num(own, "seenByAgent", -1) == idB && Json.num(own, "seenByCustomer", -1) == idC, "An vào lại sai mốc: " + own);
            again.stop();
        });

        long normalPingMs = Config.pingMs;
        Config.pingMs = 300; // đo RTT nhanh cho kịp test
        ChatApp srv13 = new ChatApp(0, Files.createTempDirectory("chat-test13"), Path.of("web-dist"));
        srv13.start();
        port = srv13.getPort();

        test("26. Giám sát mạng: chỉ quản lý xem, đo đúng RTT, không lộ nội dung, không chờ khóa của phần chat", () -> {
            Client an = login("An", "nv1", "matkhau1");
            Client lan = Client.connect("Lan");
            String lanToken = joinToken(lan, "tu-van");
            Client guest = Client.connect("chưa đăng nhập");
            for (Client other : new Client[]{an, lan, guest}) {
                other.send("type", "monitor_start");
                other.await("error");
            }

            Client manager = login("quản lý", "ql1", "matkhauql1");
            manager.send("type", "monitor_start");
            manager.await("monitor");
            an.expectNone("monitor", m -> true, 0);
            lan.expectNone("monitor", m -> true, 0);

            // Trả PONG lạ thì không tính, trả đúng nhưng trễ 150 ms thì RTT phải từ 150 ms
            try (Raw raw = new Raw().handshake()) {
                int clientPort = raw.s.getLocalPort();
                Object[] ping = raw.read();
                check((Integer) ping[0] == 9 && ((byte[]) ping[1]).length == 8, "PING phải mang 8 byte giờ gửi");
                raw.frame(true, 10, new byte[]{1, 2, 3, 4, 5, 6, 7, 8}, true);
                raw.frame(true, 10, new byte[0], true);
                manager.clear();
                Map<String, Object> row = connByPort(manager.await("monitor", m -> connByPort(m, clientPort) != null, 3000), clientPort);
                check(row.get("rttMs") == null && row.get("role") == null, "PONG lạ không được tính RTT: " + row);

                // Trả lời chậm hơn nhịp PING thì PING đó đã bị thay, nên phải giữ dưới 300 ms
                long end = System.currentTimeMillis() + 2000;
                while (System.currentTimeMillis() < end) {
                    ping = raw.read();
                    if ((Integer) ping[0] != 9) continue;
                    Thread.sleep(150);
                    raw.frame(true, 10, (byte[]) ping[1], true);
                }
                manager.clear();
                Map<String, Object> snapshot = manager.await("monitor", m -> connByPort(m, clientPort) != null, 3000);
                row = connByPort(snapshot, clientPort);
                check(row.get("rttMs") != null, "phải đo được RTT");
                double rtt = ((Number) row.get("rttMs")).doubleValue();
                check(rtt >= 150 && rtt < 1000, "RTT phải từ 150 ms, đo được " + rtt);
                check(Json.num(row, "framesIn", 0) >= 4 && Json.num(row, "bytesIn", 0) > 0 && Json.num(row, "framesOut", 0) > 0, "đếm sai: " + row);
                boolean sawPong = false;
                for (Object item : list(snapshot.get("frames"))) {
                    Map<String, Object> frame = map(item);
                    boolean pong = Json.num(frame, "opcode", 0) == 10 && Json.num(frame, "length", 0) == 8;
                    if (pong && row.get("id").equals(frame.get("conn")) && Json.bool(frame, "incoming") && Json.bool(frame, "masked")) sawPong = true;
                }
                check(sawPong, "nhật ký phải có PONG vào, có mask, dài 8 byte");
            }

            String secret = "Nội dung bí mật 123";
            lan.send("type", "msg", "text", secret);
            an.await("message", m -> secret.equals(msgOf(m).get("text")), 3000);
            manager.clear();
            Map<String, Object> snapshot = manager.await("monitor");
            String text = Json.stringify(snapshot);
            for (String hidden : new String[]{secret, lanToken, "matkhau"}) check(!text.contains(hidden), "bị lộ: " + hidden);
            Set<String> allowed = new HashSet<>(Arrays.asList("ts", "conn", "incoming", "opcode", "fin", "masked", "length"));
            List<Object> frames = list(snapshot.get("frames"));
            check(!frames.isEmpty() && frames.size() <= 100, "chỉ giữ 100 frame gần nhất");
            for (Object frame : frames) check(map(frame).keySet().equals(allowed), "frame chỉ được có phần đầu: " + frame);
            check(!list(snapshot.get("history")).isEmpty(), "phải có lịch sử cho biểu đồ");

            // Giữ khóa của phần chat 2,5 giây: số liệu vẫn phải tới đều
            Thread holder = new Thread(() -> {
                synchronized (Database.LOCK) {
                    try { Thread.sleep(2500); } catch (InterruptedException ignored) { }
                }
            });
            holder.start();
            Thread.sleep(100);
            manager.clear();
            manager.await("monitor", m -> true, 1500);
            manager.await("monitor", m -> true, 1500);
            check(holder.isAlive(), "khóa chat phải vẫn đang bị giữ");
            holder.join();

            // Thôi xem, hoặc đăng xuất, thì không nhận nữa
            manager.send("type", "monitor_stop");
            Thread.sleep(200);
            manager.clear();
            manager.expectNone("monitor", m -> true, 1300);
            manager.send("type", "monitor_start");
            manager.await("monitor");
            manager.send("type", "logout");
            manager.await("logged_out");
            Thread.sleep(200);
            manager.clear();
            manager.expectNone("monitor", m -> true, 1300);
        });
        srv13.stop();
        Config.pingMs = normalPingMs;

        test("27. Công cụ thử tải: không mất tin, không lỗi, không đụng data/", () -> {
            Path real = Paths.get("data", "db.json");
            String before = fileText(real);
            LoadTest.Result r = LoadTest.runLevel(12, 3, 1, false);
            check(r.agents == 3 && r.customers == 9, "12 kết nối phải là 3 nhân viên + 9 khách");
            check(r.errors == 0 && r.lost == 0, "lỗi=" + r.errors + " mất=" + r.lost);
            check(r.received > 0 && r.received == r.sent, "nhận " + r.received + ", gửi " + r.sent);
            check(r.p50Ms > 0 && r.p50Ms <= r.p95Ms && r.p95Ms <= r.p99Ms, "phân vị sai");
            check(java.util.Objects.equals(before, fileText(real)), "không được sửa data/");
        });

        test("28. db.json: đủ 10 bảng, hai server không dùng chung, file hỏng thì không bị ghi đè", () -> {
            Path dir = Files.createTempDirectory("chat-test-db");
            ChatApp app = new ChatApp(0, dir, Path.of("web-dist"));
            app.start();
            port = app.getPort();
            joinDepartment("Lan", "tu-van");
            boolean blocked = false;
            Process second = new ProcessBuilder(Paths.get(System.getProperty("java.home"), "bin", "java").toString(),
                    "-Dfile.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "Main", "18299", "--data", dir.toString())
                    .redirectErrorStream(true).redirectOutput(dir.resolve("second.log").toFile()).start();
            blocked = second.waitFor(20, java.util.concurrent.TimeUnit.SECONDS) && second.exitValue() != 0;
            second.destroyForcibly();
            check(blocked, "server thứ hai không được dùng chung thư mục dữ liệu");
            app.stop();

            Path db = dir.resolve("db.json");
            Map<String, Object> tables = Json.parseObject(fileText(db));
            check(tables.keySet().equals(new HashSet<>(Arrays.asList("departments", "agents", "customers", "sessions", "notes", "ratings", "media", "audit", "templates", "settings", "announcements", "faqs"))), "thiếu bảng: " + tables.keySet());
            check(list(tables.get("sessions")).size() == 1 && list(tables.get("departments")).size() == 5, "tắt server phải ghi đủ dữ liệu");

            String broken = "{\"agents\": [";
            Files.write(db, broken.getBytes(StandardCharsets.UTF_8));
            String reason = "";
            try {
                new ChatApp(0, dir, Path.of("web-dist"));
            } catch (IOException e) {
                reason = e.getMessage();
            }
            check(reason.contains("db.json bị hỏng"), "phải báo file hỏng, nhận: " + reason);
            check(broken.equals(fileText(db)), "không được ghi đè file hỏng");
        });

        ChatApp srv14 = new ChatApp(0, Files.createTempDirectory("chat-test14"), Path.of("web-dist"));
        srv14.start();
        port = srv14.getPort();
        test("29. Phân quyền: mọi lệnh đều có trong bảng, sai vai trò thì bị chặn", () -> {
            // Lệnh -> ai được gọi: 0 chưa đăng nhập, K khách, N nhân viên, Q quản lý
            Map<String, String> allowed = new HashMap<>();
            for (String type : new String[]{"login", "register", "resume"}) allowed.put(type, "0");
            allowed.put("departments", "0KNQ");
            for (String type : new String[]{"history", "customer_join", "rate", "leave", "leave_note"}) allowed.put(type, "K");
            // Quản lý qua được middleware vì có thể đã tiếp quản cuộc chat; chưa tiếp quản thì service chặn (test 45)
            for (String type : new String[]{"msg", "typing", "seen", "react", "recall", "pin", "end_session"}) allowed.put(type, "KNQ");
            for (String type : new String[]{"queue_pick", "transfer", "set_paused"}) allowed.put(type, "N");
            for (String type : new String[]{"note_done", "logout", "customer_history"}) allowed.put(type, "NQ");
            for (String type : new String[]{"agent_create", "agent_update", "agent_reset_password", "agent_set_disabled", "agent_set_max", "chat_watch", "chat_unwatch", "chat_assign", "chat_whisper", "chat_take_over", "monitor_start", "monitor_stop"}) allowed.put(type, "Q");
            for (String type : new String[]{"chat_search", "chat_record", "report", "audit"}) allowed.put(type, "Q");
            for (String type : new String[]{"department_create", "department_rename", "department_hide", "hours_save", "template_save", "template_remove", "customer_block", "customer_unblock", "blocked_customers"}) allowed.put(type, "Q");
            for (String type : new String[]{"profile_update", "password_change", "avatar_remove"}) allowed.put(type, "KNQ");
            allowed.put("announce", "Q");
            allowed.put("announcement_read", "N");
            allowed.put("faq_save", "Q");
            allowed.put("faq_remove", "Q");
            allowed.put("message_remove", "Q");
            check(allowed.keySet().equals(routes.Routes.create().types()), "bảng quyền thiếu hoặc thừa lệnh: " + routes.Routes.create().types());

            Map<String, Client> people = new LinkedHashMap<>();
            people.put("0", Client.connect("chưa đăng nhập"));
            Client lan = Client.connect("Lan");
            register(lan, "Lan");
            people.put("K", lan);
            people.put("N", login("An", "nv1", "matkhau1"));
            people.put("Q", login("quản lý", "ql1", "matkhauql1"));
            Set<String> reasons = new HashSet<>(Arrays.asList(constants.Errors.NOT_SIGNED_IN, constants.Errors.ALREADY_SIGNED_IN, constants.Errors.NO_PERMISSION));
            for (Map.Entry<String, String> rule : allowed.entrySet()) {
                for (Map.Entry<String, Client> person : people.entrySet()) {
                    if (rule.getValue().contains(person.getKey())) continue;
                    // Tự khai role trong tin cũng không được tính
                    person.getValue().send("type", rule.getKey(), "role", "manager");
                    String reply = String.valueOf(person.getValue().await("error").get("message"));
                    check(reasons.contains(reply), rule.getKey() + " với " + person.getKey() + " phải bị chặn vì quyền, nhận: " + reply);
                }
                Thread.sleep(210); // dưới mức chống spam 5 tin/giây
            }
        });

        test("30. Đếm khách nhắn nhiều phòng: quản lý thấy cùng một tên đăng nhập, nhân viên thì không thấy", () -> {
            ChatApp server = new ChatApp(0, Files.createTempDirectory("chattest-dem-khach"), Paths.get("web-dist"));
            server.start();
            port = server.getPort();

            Client an = login("An", "nv1", "matkhau1");
            Client kyThuat = login("Kỹ thuật", "nv3", "matkhau3");
            Client lan = joinDepartment("Lan", "tu-van");
            an.await("session_start");
            lan.send("type", "customer_join", "issue", "máy hỏng", "department", "ky-thuat");
            kyThuat.await("session_start");

            // Lan đang chat hai phòng, giờ chờ thêm ở phòng thứ ba
            Client thanhToan = login("Thanh toán", "nv4", "matkhau4");
            thanhToan.send("type", "set_paused", "paused", true);
            Client ql = login("ql1", "ql1", "matkhauql1");
            ql.await("agents", m -> Json.stringify(m).contains("\"paused\":true"), 3000);
            lan.send("type", "customer_join", "issue", "hỏi phí", "department", "thanh-toan");
            lan.await("joined");
            Map<String, Object> queue = ql.await("queue", m -> list(m.get("items")).size() == 1, 3000);
            Object username = map(list(queue.get("items")).get(0)).get("customer");
            check(username != null, "quản lý phải thấy khách nào đang chờ: " + queue);
            Client ql2 = login("ql1 vào lại", "ql1", "matkhauql1");
            List<Object> chats = list(ql2.await("active_chats", m -> list(m.get("items")).size() == 2, 3000).get("items"));
            for (Object chat : chats) {
                check(username.equals(map(chat).get("customer")), "hai cuộc chat phải cùng một khách: " + chat);
            }
            Map<String, Object> staffQueue = thanhToan.await("queue", m -> list(m.get("items")).size() == 1, 3000);
            check(!map(list(staffQueue.get("items")).get(0)).containsKey("customer"), "nhân viên không được thấy tên đăng nhập của khách");

            server.stop();
        });
        test("31. Nhân viên tự chọn khách đang chờ: vượt mức 3, giữ cuộc cũ, sai phòng hay đang nghỉ thì bị chặn", () -> {
            ChatApp server = new ChatApp(0, Files.createTempDirectory("chattest-chon-khach"), Paths.get("web-dist"));
            server.start();
            port = server.getPort();

            Client an = login("An", "nv1", "matkhau1");
            Client kyThuat = login("Kỹ thuật", "nv3", "matkhau3");
            for (int i = 1; i <= 3; i++) {
                joinDepartment("Khách " + i, "tu-van");
                an.await("session_start");
            }
            Client bon = joinDepartment("Khách 4", "tu-van");
            Client nam = joinDepartment("Khách 5", "tu-van");
            Map<String, Object> queue = an.await("queue", m -> list(m.get("items")).size() == 2, 3000);
            String idBon = (String) map(list(queue.get("items")).get(0)).get("sessionId");
            String idNam = (String) map(list(queue.get("items")).get(1)).get("sessionId");

            kyThuat.send("type", "queue_pick", "sessionId", idNam);
            check(constants.Errors.NOT_YOUR_SESSION.equals(kyThuat.await("error").get("message")), "phòng khác không được chọn");

            // Chọn người đứng thứ hai: người thứ nhất vẫn giữ nguyên chỗ
            an.send("type", "queue_pick", "sessionId", idNam);
            Map<String, Object> picked = map(an.await("session_start").get("session"));
            check(idNam.equals(picked.get("id")), "phải nhận đúng khách vừa chọn: " + picked);
            nam.await("status", m -> "active".equals(m.get("status")), 3000);
            Map<String, Object> left = an.await("queue", m -> list(m.get("items")).size() == 1, 3000);
            check(idBon.equals(map(list(left.get("items")).get(0)).get("sessionId")), "người chưa được chọn vẫn chờ: " + left);

            an.send("type", "queue_pick", "sessionId", idNam);
            check(constants.Errors.NOT_IN_QUEUE.equals(an.await("error").get("message")), "đã nhận rồi thì không chọn lại được");

            an.send("type", "set_paused", "paused", true);
            an.send("type", "queue_pick", "sessionId", idBon);
            check(constants.Errors.YOU_ARE_PAUSED.equals(an.await("error").get("message")), "đang nghỉ thì không được chọn");

            // Vào lại vẫn đủ 4 cuộc: chọn thêm không đóng cuộc nào
            Client anAgain = Client.connect("An vào lại");
            enter(anAgain, "nv1", "matkhau1");
            Map<String, Object> desk = anAgain.await("login_ok");
            check(list(desk.get("sessions")).size() == 4, "phải giữ cả 4 cuộc chat");

            server.stop();
        });
        test("32. Gửi ảnh/video: đúng người mới gửi và xem được, chặn sai loại, quá lớn, gửi quá nhanh; bật lại server vẫn còn", () -> {
            Path dir = Files.createTempDirectory("chattest-anh-video");
            ChatApp server = new ChatApp(0, dir, Paths.get("web-dist"));
            server.start();
            port = server.getPort();

            Client an = Client.connect("An");
            String anToken = loginToken(an, "nv1", "matkhau1");
            Client kyThuat = Client.connect("Kỹ thuật");
            String kyThuatToken = loginToken(kyThuat, "nv3", "matkhau3");
            Client ql = Client.connect("Quản lý");
            String qlToken = loginToken(ql, "ql1", "matkhauql1");
            Client lan = Client.connect("Lan");
            String lanToken = register(lan, "Lan");
            lan.send("type", "customer_join", "issue", "máy bị vỡ màn hình", "department", "tu-van");
            String sessionId = (String) map(lan.await("joined").get("session")).get("id");
            an.await("session_start");
            Client minh = Client.connect("Minh");
            String minhToken = register(minh, "Minh");

            // Khách gửi ảnh: cả hai phía nhận được tin có đính kèm, nội dung chữ để trống
            byte[] png = fakePng(2000);
            java.net.http.HttpResponse<String> sent = upload(lanToken, sessionId, "image/png", png, "anh-1");
            check(sent.statusCode() == 200, "gửi ảnh phải được: " + sent.statusCode() + " " + sent.body());
            Map<String, Object> atAgent = msgOf(an.await("message", m -> msgOf(m).get("attachment") != null, 3000));
            Map<String, Object> attachment = map(atAgent.get("attachment"));
            check("image".equals(attachment.get("kind")) && "image/png".equals(attachment.get("mime")) && Json.num(attachment, "size", 0) == 2000, "thông tin ảnh sai: " + attachment);
            check("customer".equals(atAgent.get("from")) && "".equals(atAgent.get("text")), "tin ảnh phải của khách, không có chữ: " + atAgent);
            lan.await("message", m -> msgOf(m).get("attachment") != null, 3000);
            String fileId = (String) attachment.get("id");
            check(fileId.length() >= 30, "mã file phải dài, không đoán được: " + fileId);

            // Xem: khách chủ phiên, nhân viên phụ trách, quản lý được; người khác thì như không có file
            for (String token : new String[]{lanToken, anToken, qlToken}) {
                java.net.http.HttpResponse<byte[]> got = download(token, fileId);
                check(got.statusCode() == 200 && Arrays.equals(png, got.body()), "người được phép phải xem được đúng file");
                check("image/png".equals(got.headers().firstValue("Content-Type").orElse("")), "phải trả đúng loại ảnh");
                check(got.headers().firstValue("X-Content-Type-Options").orElse("").equals("nosniff"), "phải có nosniff");
            }
            check(download(minhToken, fileId).statusCode() == 404, "khách khác không được xem");
            check(download(kyThuatToken, fileId).statusCode() == 404, "nhân viên không phụ trách không được xem");
            check(download(null, fileId).statusCode() == 401, "chưa đăng nhập không được xem");
            check(download("token-gia-mao", fileId).statusCode() == 401, "token giả không được xem");
            check(download(anToken, "khong-co-file-nay").statusCode() == 404, "mã file lạ phải 404");
            check(download(anToken, "..%2Fdb.json").statusCode() == 404, "không được lách ra ngoài thư mục");

            // Gửi lại đúng mã tin (rớt mạng gửi lại): không có tin thứ hai
            java.net.http.HttpResponse<String> again = upload(lanToken, sessionId, "image/png", png, "anh-1");
            check(again.statusCode() == 200 && again.body().contains("duplicate"), "gửi trùng phải được bỏ qua: " + again.body());
            an.expectNone("message", m -> msgOf(m).get("attachment") != null, 400);

            // Nhân viên gửi video
            java.net.http.HttpResponse<String> video = upload(anToken, sessionId, "video/mp4", fakeMp4(5000), "video-1");
            check(video.statusCode() == 200, "nhân viên gửi video phải được: " + video.body());
            Map<String, Object> videoMessage = msgOf(lan.await("message", m -> msgOf(m).get("attachment") != null, 3000));
            check("agent".equals(videoMessage.get("from")) && "video".equals(map(videoMessage.get("attachment")).get("kind")), "khách phải nhận video của nhân viên");

            // Sai quyền. Xóa hộp thư của An trước để chắc mọi tin đính kèm về sau đều là tin mới
            an.clear();
            check(upload(qlToken, sessionId, "image/png", png, null).statusCode() == 403, "quản lý chỉ xem, không gửi");
            check(upload(minhToken, sessionId, "image/png", png, null).statusCode() == 403, "khách khác không gửi vào phiên của Lan được");
            check(upload(kyThuatToken, sessionId, "image/png", png, null).statusCode() == 403, "nhân viên không phụ trách không gửi được");
            check(upload(null, sessionId, "image/png", png, null).statusCode() == 401, "chưa đăng nhập không gửi được");

            // Sai loại, nội dung không khớp, quá lớn
            java.net.http.HttpResponse<String> pdf = upload(lanToken, sessionId, "application/pdf", fakeFile(500, '%', 'P', 'D', 'F'), null);
            check(pdf.statusCode() == 415 && pdf.body().contains("Chỉ gửi được"), "PDF phải bị từ chối: " + pdf.body());
            byte[] html = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);
            check(upload(lanToken, sessionId, "image/png", html, null).statusCode() == 415, "trang web đội lốt ảnh phải bị từ chối");
            check(upload(lanToken, sessionId, "image/png", fakeMp4(500), null).statusCode() == 415, "khai ảnh mà gửi video phải bị từ chối");
            check(upload(lanToken, sessionId, "image/png", new byte[0], null).statusCode() == 400, "file trống phải bị từ chối");
            long normalImage = Config.maxImageBytes;
            Config.maxImageBytes = 1000;
            java.net.http.HttpResponse<String> big = upload(lanToken, sessionId, "image/png", png, null);
            Config.maxImageBytes = normalImage;
            check(big.statusCode() == 413 && big.body().contains("quá lớn"), "ảnh quá lớn phải bị từ chối: " + big.statusCode());

            // Thiếu Content-Length, và gửi thiếu byte rồi đứt kết nối
            try (Raw raw = new Raw()) {
                String reply = raw.http("POST /upload?session=" + sessionId + " HTTP/1.1\r\nHost: x\r\nAuthorization: Bearer " + lanToken
                        + "\r\nContent-Type: image/png\r\n\r\n");
                check(reply.startsWith("HTTP/1.1 411"), "thiếu Content-Length phải trả 411: " + reply);
            }
            try (Raw raw = new Raw()) {
                raw.out.write(("POST /upload?session=" + sessionId + " HTTP/1.1\r\nHost: x\r\nAuthorization: Bearer " + lanToken
                        + "\r\nContent-Type: image/png\r\nContent-Length: 2000\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
                raw.out.write(fakePng(100));
                raw.s.shutdownOutput(); // gửi 100/2000 byte rồi ngừng
                String reply = raw.http("");
                check(reply.startsWith("HTTP/1.1 400") && reply.contains("bị thiếu"), "gửi thiếu phải báo lỗi: " + reply);
            }
            an.expectNone("message", m -> msgOf(m).get("attachment") != null, 300);
            File[] leftovers = dir.resolve("uploads").toFile().listFiles((folder, name) -> name.endsWith(".tmp"));
            check(leftovers != null && leftovers.length == 0, "không được bỏ lại file tạm");

            // Gửi quá nhanh: An đã gửi 1 video, cho tối đa 2 file/phút thì file thứ 3 bị chặn
            int normalRate = Config.uploadsPerMinute;
            Config.uploadsPerMinute = 2;
            check(upload(anToken, sessionId, "image/png", png, null).statusCode() == 200, "file thứ hai vẫn được");
            java.net.http.HttpResponse<String> fast = upload(anToken, sessionId, "image/png", png, null);
            Config.uploadsPerMinute = normalRate;
            check(fast.statusCode() == 429, "gửi quá nhanh phải bị chặn: " + fast.statusCode());

            // Phiên đã kết thúc thì không gửi thêm được, nhưng vẫn xem lại được
            lan.send("type", "end_session", "sessionId", sessionId);
            lan.await("status", m -> "ended".equals(m.get("status")), 3000);
            check(upload(lanToken, sessionId, "image/png", png, null).statusCode() == 403, "phiên đã đóng không gửi được");
            check(download(lanToken, fileId).statusCode() == 200, "phiên đã đóng vẫn xem lại được ảnh");
            server.stop();

            // Bật lại server: thông tin file trong db.json, nội dung trong uploads/ vẫn còn
            ChatApp again2 = new ChatApp(0, dir, Paths.get("web-dist"));
            again2.start();
            port = again2.getPort();
            java.net.http.HttpResponse<byte[]> afterRestart = download(lanToken, fileId);
            check(afterRestart.statusCode() == 200 && Arrays.equals(png, afterRestart.body()), "bật lại server vẫn xem được ảnh");
            Map<String, Object> tables = Json.parseObject(fileText(dir.resolve("db.json")));
            check(list(tables.get("media")).size() == 3, "bảng media phải có 3 file: " + list(tables.get("media")).size());
            check(Files.size(dir.resolve("uploads").resolve(fileId)) == 2000, "nội dung ảnh nằm riêng trong uploads/");
            again2.stop();
        });

        test("33. Profile: đổi tên, số điện thoại, email, mật khẩu, ảnh đại diện; chỉ người làm việc cùng thấy ảnh; bật lại vẫn còn", () -> {
            Path dir = Files.createTempDirectory("chattest-profile");
            ChatApp server = new ChatApp(0, dir, Paths.get("web-dist"));
            server.start();
            port = server.getPort();

            Client an = Client.connect("An");
            String anToken = loginToken(an, "nv1", "matkhau1");
            Client kyThuat = Client.connect("Kỹ thuật");
            String kyThuatToken = loginToken(kyThuat, "nv3", "matkhau3");
            Client ql = Client.connect("Quản lý");
            String qlToken = loginToken(ql, "ql1", "matkhauql1");
            Client lan = Client.connect("Lan");
            String lanToken = register(lan, "Lan");
            String lanUser = "khach_" + accounts;
            lan.send("type", "customer_join", "issue", "hỏi gói cước", "department", "tu-van");
            String sessionId = (String) map(lan.await("joined").get("session")).get("id");
            an.await("session_start");
            Client minh = Client.connect("Minh");
            String minhToken = register(minh, "Minh");

            // Khách đổi thông tin: nhân viên đang chat với khách thấy ngay tên, số, email mới
            lan.send("type", "profile_update", "name", "  Lan   Anh ", "phone", "0901 234 567", "email", " Lan@Gmail.com ");
            Map<String, Object> saved = map(lan.await("profile_saved").get("profile"));
            check("Lan Anh".equals(saved.get("name")) && "0901 234 567".equals(saved.get("phone")) && "lan@gmail.com".equals(saved.get("email")), "profile phải được làm sạch rồi lưu: " + saved);
            Map<String, Object> contact = an.await("customer_profile", m -> sessionId.equals(m.get("sessionId")), 3000);
            check("Lan Anh".equals(contact.get("customerName")) && "0901 234 567".equals(contact.get("customerPhone")), "nhân viên phải thấy thông tin mới: " + contact);
            for (String[] bad : new String[][]{{"", "", "", "họ tên"}, {"Lan", "abc", "", "số điện thoại"}, {"Lan", "", "lan@", "email"}}) {
                lan.send("type", "profile_update", "name", bad[0], "phone", bad[1], "email", bad[2]);
                String reply = String.valueOf(lan.await("error").get("message"));
                check(reply.equals(constants.Errors.NAME_INVALID) || reply.equals(constants.Errors.PHONE_INVALID) || reply.equals(constants.Errors.EMAIL_INVALID), bad[3] + " sai phải bị từ chối: " + reply);
            }

            // Nhân viên đổi số điện thoại: quản lý thấy, đồng nghiệp không thấy
            an.send("type", "profile_update", "name", "Nguyễn Văn An", "phone", "0912 000 111", "email", "");
            an.await("profile_saved");
            Map<String, Object> forManager = ql.await("agents", m -> Json.stringify(m).contains("0912 000 111"), 3000);
            check(forManager != null, "quản lý phải thấy số điện thoại nhân viên");
            Map<String, Object> forColleague = kyThuat.await("agents", m -> true, 3000);
            check(!Json.stringify(forColleague).contains("0912 000 111"), "đồng nghiệp không được thấy số điện thoại");

            // Ảnh đại diện của khách: chính khách, nhân viên phụ trách, quản lý xem được; người khác thì không
            byte[] lanPhoto = fakePng(3000);
            java.net.http.HttpResponse<String> up = uploadAvatar(lanToken, "image/png", lanPhoto);
            check(up.statusCode() == 200, "đổi ảnh đại diện phải được: " + up.body());
            String lanAvatar = (String) Json.parseObject(up.body()).get("avatar");
            check(lanAvatar.equals(map(lan.await("profile_saved").get("profile")).get("avatar")), "khách phải nhận profile có ảnh mới");
            check(lanAvatar.equals(an.await("customer_profile", m -> lanAvatar.equals(m.get("customerAvatar")), 3000).get("customerAvatar")), "nhân viên phải thấy ảnh mới của khách");
            for (String token : new String[]{lanToken, anToken, qlToken}) {
                java.net.http.HttpResponse<byte[]> got = download(token, lanAvatar);
                check(got.statusCode() == 200 && Arrays.equals(lanPhoto, got.body()), "người làm việc cùng phải xem được ảnh khách");
            }
            check(download(minhToken, lanAvatar).statusCode() == 404, "khách khác không xem được ảnh của Lan");
            check(download(kyThuatToken, lanAvatar).statusCode() == 404, "nhân viên chưa từng phụ trách Lan không xem được");

            // Ảnh đại diện của nhân viên: khách của mình và đồng nghiệp xem được, khách lạ thì không
            java.net.http.HttpResponse<String> anUp = uploadAvatar(anToken, "image/png", fakePng(1500));
            String anAvatar = (String) Json.parseObject(anUp.body()).get("avatar");
            lan.await("status", m -> anAvatar.equals(m.get("agentAvatar")), 3000);
            check(download(lanToken, anAvatar).statusCode() == 200, "khách của An xem được ảnh An");
            check(download(kyThuatToken, anAvatar).statusCode() == 200, "đồng nghiệp xem được ảnh An");
            check(download(minhToken, anAvatar).statusCode() == 404, "khách chưa từng chat với An không xem được");

            // Sai loại, quá lớn, chưa đăng nhập
            check(uploadAvatar(lanToken, "video/mp4", fakeMp4(500)).statusCode() == 415, "ảnh đại diện không được là video");
            check(uploadAvatar(lanToken, "image/png", "<html>".getBytes(StandardCharsets.UTF_8)).statusCode() == 415, "file giả ảnh phải bị chặn");
            check(uploadAvatar(null, "image/png", lanPhoto).statusCode() == 401, "chưa đăng nhập không đổi ảnh được");
            long normalAvatar = Config.maxAvatarBytes;
            Config.maxAvatarBytes = 1000;
            int bigStatus = uploadAvatar(lanToken, "image/png", lanPhoto).statusCode();
            Config.maxAvatarBytes = normalAvatar;
            check(bigStatus == 413, "ảnh đại diện quá lớn phải bị chặn: " + bigStatus);

            // Đổi ảnh mới thì ảnh cũ bị xóa hẳn; bỏ ảnh thì quay về chữ cái
            String secondAvatar = (String) Json.parseObject(uploadAvatar(lanToken, "image/png", fakePng(2500)).body()).get("avatar");
            check(download(lanToken, lanAvatar).statusCode() == 404 && !Files.exists(dir.resolve("uploads").resolve(lanAvatar)), "ảnh cũ phải bị xóa");
            lan.clear();
            lan.send("type", "avatar_remove");
            check(map(lan.await("profile_saved").get("profile")).get("avatar") == null, "bỏ ảnh thì avatar là null");
            check(download(lanToken, secondAvatar).statusCode() == 404, "ảnh vừa bỏ cũng bị xóa");

            // Đổi mật khẩu
            lan.send("type", "password_change", "oldPassword", "sai-roi", "newPassword", "matkhau-moi-1");
            check(constants.Errors.OLD_PASSWORD_WRONG.equals(lan.await("error").get("message")), "sai mật khẩu cũ phải bị từ chối");
            lan.send("type", "password_change", "oldPassword", CUSTOMER_PASSWORD, "newPassword", CUSTOMER_PASSWORD);
            check(constants.Errors.PASSWORD_SAME.equals(lan.await("error").get("message")), "mật khẩu mới trùng cũ phải bị từ chối");
            lan.send("type", "password_change", "oldPassword", CUSTOMER_PASSWORD, "newPassword", "ngan");
            check(constants.Errors.PASSWORD_INVALID.equals(lan.await("error").get("message")), "mật khẩu mới quá ngắn phải bị từ chối");
            lan.send("type", "password_change", "oldPassword", CUSTOMER_PASSWORD, "newPassword", "matkhau-moi-1");
            String newToken = (String) lan.await("password_changed").get("token");
            check(newToken != null && !newToken.equals(lanToken), "đổi mật khẩu phải cấp token mới");
            Client oldPlace = Client.connect("máy cũ của Lan");
            oldPlace.send("type", "resume", "token", lanToken);
            oldPlace.await("resume_failed");
            Client wrongOld = Client.connect("mật khẩu cũ");
            wrongOld.send("type", "login", "username", lanUser, "password", CUSTOMER_PASSWORD);
            wrongOld.await("login_error");
            Client fresh = Client.connect("mật khẩu mới");
            Map<String, Object> ok = customerLogin(fresh, lanUser, "matkhau-moi-1");
            check("0901 234 567".equals(ok.get("phone")) && "Lan Anh".equals(ok.get("name")), "đăng nhập lại phải có profile: " + ok);

            // Nhân viên đổi mật khẩu: token cũ hết dùng
            an.send("type", "password_change", "oldPassword", "matkhau1", "newPassword", "matkhau1-moi");
            an.await("password_changed");
            Client anOld = Client.connect("An token cũ");
            anOld.send("type", "resume", "token", anToken);
            anOld.await("resume_failed");
            server.stop();

            // Bật lại server: profile, ảnh đại diện, mật khẩu mới vẫn còn
            ChatApp again = new ChatApp(0, dir, Paths.get("web-dist"));
            again.start();
            port = again.getPort();
            Client anBack = Client.connect("An sau khi bật lại");
            Map<String, Object> desk = login("An mới", "nv1", "matkhau1-moi").await("agents", m -> true, 3000);
            check(desk != null, "An đăng nhập bằng mật khẩu mới");
            enter(anBack, "nv1", "matkhau1-moi");
            Map<String, Object> me = anBack.await("login_ok");
            check(anAvatar.equals(me.get("avatar")) && "0912 000 111".equals(me.get("phone")), "profile nhân viên phải còn sau khi bật lại: " + me.get("avatar"));
            Map<String, Object> sessionView = map(list(me.get("sessions")).get(0));
            check("0901 234 567".equals(sessionView.get("customerPhone")) && "Lan Anh".equals(sessionView.get("customerName")), "nhân viên vẫn thấy thông tin khách: " + sessionView);
            again.stop();
        });

        test("34. Tin cũ cho nhân viên: người đang tiếp thấy mọi phòng, người khác và lúc hết tiếp thì không", () -> {
            Path dir = Files.createTempDirectory("chattest-tin-cu");
            ChatApp server = new ChatApp(0, dir, Paths.get("web-dist"));
            server.start();
            port = server.getPort();

            Client an = login("An", "nv1", "matkhau1");
            Client chau = Client.connect("Châu");
            String chauToken = loginToken(chau, "nv3", "matkhau3");
            Client dung = login("Dũng", "nv4", "matkhau4");
            Client ql = login("quản lý", "ql1", "matkhauql1");
            Client lan = Client.connect("Lan");
            String lanToken = register(lan, "Lan");

            // Cuộc 1 ở Tư vấn, có một ảnh, đã kết thúc
            lan.send("type", "customer_join", "issue", "hỏi gói cước", "department", "tu-van");
            String first = (String) map(lan.await("joined").get("session")).get("id");
            an.await("session_start");
            upload(lanToken, first, "image/png", fakePng(900), "anh-cu");
            String photo = (String) map(msgOf(an.await("message", m -> msgOf(m).get("attachment") != null, 3000)).get("attachment")).get("id");
            check(download(chauToken, photo).statusCode() == 404, "chưa tiếp Lan thì không xem được ảnh");
            lan.send("type", "end_session", "sessionId", first);
            an.await("session_ended");

            // Cuộc 2 ở Tư vấn vẫn mở, cuộc 3 sang Kỹ thuật
            lan.send("type", "customer_join", "issue", "hỏi lại gói cước", "department", "tu-van");
            String second = (String) map(lan.await("joined").get("session")).get("id");
            an.await("session_start");
            an.send("type", "customer_history", "sessionId", second);
            check(Json.stringify(an.await("customer_history")).contains("hỏi gói cước"), "mở lại phiên thì nhân viên vẫn thấy tin phiên trước");
            lan.send("type", "customer_join", "issue", "máy hỏng", "department", "ky-thuat");
            String third = (String) map(lan.await("joined").get("session")).get("id");
            chau.await("session_start");

            chau.send("type", "customer_history", "sessionId", third);
            List<Object> rows = list(chau.await("customer_history").get("sessions"));
            check(rows.size() == 2, "Châu phải thấy 2 cuộc ở Tư vấn, nhận " + rows.size());
            check(first.equals(map(rows.get(0)).get("id")) && Boolean.FALSE.equals(map(rows.get(0)).get("open")), "cuộc cũ trước, đã xong");
            check(second.equals(map(rows.get(1)).get("id")) && Boolean.TRUE.equals(map(rows.get(1)).get("open")), "cuộc sau còn mở");
            check("Tư vấn".equals(map(rows.get(0)).get("departmentName")), "phải ghi rõ phòng nào: " + map(rows.get(0)).get("departmentName"));
            check(download(chauToken, photo).statusCode() == 200, "đang tiếp Lan thì xem được ảnh trong tin cũ");

            // Quản lý xem được cuộc đang diễn ra; nhân viên khác và khách thì không
            ql.send("type", "customer_history", "sessionId", third);
            check(list(ql.await("customer_history").get("sessions")).size() == 2, "quản lý cũng thấy tin cũ");
            dung.send("type", "customer_history", "sessionId", third);
            check(constants.Errors.NOT_YOUR_SESSION.equals(dung.await("error").get("message")), "người không tiếp Lan phải bị chặn");

            // Tiếp xong là hết quyền
            chau.send("type", "end_session", "sessionId", third);
            chau.await("session_ended");
            chau.send("type", "customer_history", "sessionId", third);
            check(constants.Errors.NOT_YOUR_SESSION.equals(chau.await("error").get("message")), "tiếp xong thì không xem tiếp được");
            check(download(chauToken, photo).statusCode() == 404, "tiếp xong thì không xem được ảnh cuộc của An nữa");
            server.stop();
        });

        test("35. Cảm xúc, trả lời, thu hồi, ghim: đúng quyền, thu hồi là xóa thật, bật lại server vẫn còn", () -> {
            Path dir = Files.createTempDirectory("chattest-zalo");
            ChatApp server = new ChatApp(0, dir, Paths.get("web-dist"));
            server.start();
            port = server.getPort();

            Client an = login("An", "nv1", "matkhau1");
            Client binh = login("Bình", "nv2", "matkhau2");
            Client ql = login("quản lý", "ql1", "matkhauql1");
            Client lan = Client.connect("Lan");
            String lanToken = register(lan, "Lan");
            lan.send("type", "customer_join", "issue", "mã đơn 123", "department", "tu-van");
            String s = (String) map(lan.await("joined").get("session")).get("id");
            // Cả hai cùng rảnh thì An (tạo trước) nhận
            an.await("session_start");
            ql.send("type", "chat_watch", "sessionId", s);
            ql.await("chat_view");
            long issue = Json.num(msgOf(lan.await("message", m -> "customer".equals(msgOf(m).get("from")), 3000)), "id", 0);

            // Cảm xúc: hai bên và quản lý đang xem đều thấy, đổi và bỏ được
            an.send("type", "react", "sessionId", s, "messageId", issue, "reaction", "heart");
            for (Client c : new Client[]{lan, an, ql}) {
                Map<String, Object> changed = msgOf(c.await("message_changed"));
                check("heart".equals(map(changed.get("reactions")).get("agent")), c.label + " phải thấy cảm xúc: " + changed);
            }
            lan.send("type", "react", "sessionId", s, "messageId", issue, "reaction", "haha");
            Map<String, Object> both = map(msgOf(lan.await("message_changed")).get("reactions"));
            check("heart".equals(both.get("agent")) && "haha".equals(both.get("customer")), "mỗi phía một cảm xúc: " + both);
            an.send("type", "react", "sessionId", s, "messageId", issue);
            check(!map(msgOf(lan.await("message_changed")).get("reactions")).containsKey("agent"), "không gửi reaction là bỏ");
            lan.send("type", "react", "sessionId", s, "messageId", issue, "reaction", "<script>");
            check(constants.Errors.REACTION_INVALID.equals(lan.await("error").get("message")), "cảm xúc lạ phải bị từ chối");
            lan.send("type", "react", "sessionId", s, "messageId", 9999, "reaction", "like");
            check(constants.Errors.MESSAGE_NOT_FOUND.equals(lan.await("error").get("message")), "tin không có thì báo lỗi");

            // Trả lời: chỉ lưu mã tin gốc; mã sai thì vẫn gửi, bỏ phần trích
            lan.send("type", "msg", "sessionId", s, "text", "số thẻ 4111", "cid", "bi-mat");
            long secret = Json.num(msgOf(an.await("message", m -> "bi-mat".equals(msgOf(m).get("cid")), 3000)), "id", 0);
            an.send("type", "msg", "sessionId", s, "text", "em xem rồi", "cid", "tra-loi", "replyTo", secret);
            Map<String, Object> reply = msgOf(lan.await("message", m -> "tra-loi".equals(msgOf(m).get("cid")), 3000));
            check(Json.num(reply, "replyTo", 0) == secret && !Json.stringify(reply).contains("4111"), "phần trích chỉ là mã tin: " + reply);
            an.send("type", "msg", "sessionId", s, "text", "trích sai", "cid", "trich-sai", "replyTo", 9999);
            check(!msgOf(lan.await("message", m -> "trich-sai".equals(msgOf(m).get("cid")), 3000)).containsKey("replyTo"), "trích tin không có thì bỏ phần trích");

            // Ghim rồi thu hồi: hết ghim, nội dung mất ở cả db.json
            an.send("type", "pin", "sessionId", s, "messageId", secret);
            check(Json.num(lan.await("pinned"), "messageId", 0) == secret, "khách phải thấy tin ghim");
            an.send("type", "recall", "sessionId", s, "messageId", secret);
            check(constants.Errors.NOT_YOUR_MESSAGE.equals(an.await("error").get("message")), "không thu hồi được tin của người khác");
            lan.send("type", "recall", "sessionId", s, "messageId", issue);
            check(constants.Errors.CANNOT_RECALL_ISSUE.equals(lan.await("error").get("message")), "câu mở đầu không thu hồi được");
            an.clear();
            lan.send("type", "recall", "sessionId", s, "messageId", secret);
            Map<String, Object> recalled = msgOf(an.await("message_changed"));
            check(Boolean.TRUE.equals(recalled.get("recalled")) && "".equals(recalled.get("text")), "tin thu hồi phải trống: " + recalled);
            check(Json.num(an.await("pinned"), "messageId", -1) == 0, "tin ghim bị thu hồi thì hết ghim");
            for (String type : new String[]{"react", "pin", "recall"}) {
                lan.send("type", type, "sessionId", s, "messageId", secret, "reaction", "like");
                check(constants.Errors.MESSAGE_NOT_FOUND.equals(lan.await("error").get("message")), type + " tin đã thu hồi phải bị từ chối");
            }

            // Thu hồi ảnh thì file cũng bị xóa
            upload(lanToken, s, "image/png", fakePng(800), "anh-nham");
            Map<String, Object> image = msgOf(an.await("message", m -> "anh-nham".equals(msgOf(m).get("cid")), 3000));
            String fileId = (String) map(image.get("attachment")).get("id");
            lan.send("type", "recall", "sessionId", s, "messageId", image.get("id"));
            check(!msgOf(an.await("message_changed")).containsKey("attachment"), "tin thu hồi không còn ảnh");
            check(download(lanToken, fileId).statusCode() == 404 && !Files.exists(dir.resolve("uploads").resolve(fileId)), "file ảnh phải bị xóa");

            // Người ngoài cuộc chat, và nhân viên mới nhận khách, không thu hồi được tin của An
            long ofAn = Json.num(reply, "id", 0);
            Thread.sleep(1000); // tránh bị chặn vì gửi nhanh
            binh.send("type", "recall", "sessionId", s, "messageId", ofAn);
            check(constants.Errors.NOT_YOUR_SESSION.equals(binh.await("error").get("message")), "Bình chưa phụ trách thì bị chặn");
            an.send("type", "transfer", "sessionId", s, "to", "nv2");
            Map<String, Object> received = map(binh.await("session_start").get("session"));
            check(Json.num(received, "agentSince", 0) >= ofAn, "Bình phải biết mình nhận khách từ tin nào");
            binh.send("type", "recall", "sessionId", s, "messageId", ofAn);
            check(constants.Errors.NOT_YOUR_MESSAGE.equals(binh.await("error").get("message")), "Bình không thu hồi được tin của An");
            binh.send("type", "pin", "sessionId", s, "messageId", ofAn);
            binh.await("pinned");
            server.stop();
            check(!fileText(dir.resolve("db.json")).contains("4111"), "nội dung thu hồi không được còn trong db.json");

            ChatApp again = new ChatApp(0, dir, Paths.get("web-dist"));
            again.start();
            port = again.getPort();
            Client back = Client.connect("Lan vào lại");
            back.send("type", "resume", "token", lanToken);
            Map<String, Object> state = map(back.await("state").get("session"));
            check(Json.num(state, "pinnedId", 0) == ofAn, "tin ghim phải còn: " + state.get("pinnedId"));
            String saved = Json.stringify(state);
            check(saved.contains("haha") && saved.contains("recalled") && saved.contains("replyTo"), "cảm xúc, thu hồi, trả lời phải còn");
            back.send("type", "end_session", "sessionId", s);
            back.await("status", m -> "ended".equals(m.get("status")), 3000);
            back.send("type", "react", "sessionId", s, "messageId", ofAn, "reaction", "like");
            check(constants.Errors.SESSION_ENDED.equals(back.await("error").get("message")), "cuộc đã xong thì không thao tác được");
            again.stop();
        });

        test("36. Quản lý chỉnh số khách tối đa: tăng thì khách chờ vào luôn, giảm thì không đuổi ai", () -> {
            Path dir = Files.createTempDirectory("chattest-so-khach");
            ChatApp server = new ChatApp(0, dir, Paths.get("web-dist"));
            server.start();
            port = server.getPort();

            Client an = login("An", "nv1", "matkhau1");
            Client ql = login("quản lý", "ql1", "matkhauql1");
            ql.send("type", "agent_set_max", "username", "nv1", "max", 1);
            ql.await("agent_saved");
            joinDepartment("Lan", "tu-van");
            an.await("session_start");
            joinDepartment("Minh", "tu-van");
            an.expectNone("session_start", m -> true, 300);

            ql.send("type", "agent_set_max", "username", "nv1", "max", 2);
            an.await("session_start");
            ql.send("type", "agent_set_max", "username", "nv1", "max", 1);
            an.await("agents", m -> Json.stringify(m).contains("\"load\":2,\"max\":1"), 3000);
            an.expectNone("session_removed", m -> true, 200);

            for (Object wrong : new Object[]{0, 21, -3, "abc"}) {
                ql.send("type", "agent_set_max", "username", "nv1", "max", wrong);
                check(constants.Errors.MAX_SESSIONS_INVALID.equals(ql.await("error").get("message")), "phải từ chối mức " + wrong);
            }
            ql.send("type", "agent_set_max", "username", "ql1", "max", 5);
            check(constants.Errors.AGENT_INVALID.equals(ql.await("error").get("message")), "chỉ chỉnh được nhân viên");
            server.stop();

            ChatApp again = new ChatApp(0, dir, Paths.get("web-dist"));
            again.start();
            port = again.getPort();
            Client back = Client.connect("An vào lại");
            enter(back, "nv1", "matkhau1");
            check(Json.num(back.await("login_ok"), "maxSessions", 0) == 1, "mức mới phải còn sau khi bật lại");
            again.stop();
        });

        test("37. Quản lý đặt lại mật khẩu: bị thoát ngay, phải đổi mật khẩu rồi mới được làm việc", () -> {
            ChatApp server = startServer(Files.createTempDirectory("chattest-dat-lai-mk"));
            Client an = Client.connect("An");
            String oldToken = loginToken(an, "nv1", "matkhau1");
            Client lan = joinDepartment("Lan", "tu-van");
            an.await("session_start");
            Client ql = login("quản lý", "ql1", "matkhauql1");

            // An quên mật khẩu, thử sai tới lúc bị chặn: đặt lại xong phải vào được ngay
            for (int i = 0; i < 6; i++) services.LoginLockService.tryAttempt("nv1", "127.0.0.1");
            ql.send("type", "agent_reset_password", "username", "ql1", "password", "matkhau-tam");
            check(constants.Errors.AGENT_INVALID.equals(errorOf(ql)), "không đặt lại được của quản lý");
            ql.send("type", "agent_reset_password", "username", "nv1", "password", "ngan");
            check(constants.Errors.PASSWORD_INVALID.equals(errorOf(ql)), "mật khẩu tạm cũng phải đủ dài");
            ql.send("type", "agent_reset_password", "username", "nv1", "password", "matkhau-tam");
            ql.await("saved");
            an.await("logged_out");
            lan.await("status", m -> "waiting".equals(m.get("status")), 3000);
            Client old = Client.connect("token cũ");
            old.send("type", "resume", "token", oldToken);
            old.await("resume_failed");

            Client back = Client.connect("An vào lại");
            enter(back, "nv1", "matkhau-tam");
            Map<String, Object> ok = back.await("login_ok", m -> true, 5000);
            check(Boolean.TRUE.equals(ok.get("mustChangePassword")), "phải báo cần đổi mật khẩu");
            back.expectNone("session_start", m -> true, 300);
            for (String type : new String[]{"set_paused", "profile_update", "queue_pick"}) {
                back.send("type", type);
                check(constants.Errors.MUST_CHANGE_PASSWORD.equals(errorOf(back)), type + " phải bị chặn khi chưa đổi mật khẩu");
            }
            check(uploadAvatar((String) ok.get("token"), "image/png", fakePng(500)).statusCode() == 401, "HTTP cũng phải bị chặn");
            back.send("type", "password_change", "oldPassword", "matkhau-tam", "newPassword", "matkhau-tam");
            check(constants.Errors.PASSWORD_SAME.equals(errorOf(back)), "không được dùng lại mật khẩu tạm");
            back.send("type", "password_change", "oldPassword", "matkhau-tam", "newPassword", "matkhau-rieng");
            back.await("password_changed", m -> true, 5000);
            back.await("session_start"); // đổi xong là nhận lại Lan
            server.stop();
        });

        test("38. Quản lý sửa nhân viên: đổi tên, chuyển phòng, khách đang chat vẫn giữ", () -> {
            Path dir = Files.createTempDirectory("chattest-sua-nv");
            ChatApp server = startServer(dir);
            Client an = login("An", "nv1", "matkhau1");
            Client lan = joinDepartment("Lan", "tu-van");
            String s = (String) map(an.await("session_start").get("session")).get("id");
            Client ql = login("quản lý", "ql1", "matkhauql1");
            ql.send("type", "agent_update", "username", "nv1", "name", "An", "department", "khong-co");
            check(constants.Errors.DEPARTMENT_INVALID.equals(errorOf(ql)), "phòng không có thì từ chối");
            ql.send("type", "agent_update", "username", "nv1", "name", "  An   Mới ", "department", "bao-hanh");
            ql.await("saved");
            Map<String, Object> profile = map(an.await("profile_saved").get("profile"));
            check("An Mới".equals(profile.get("name")) && "bao-hanh".equals(profile.get("department")), "An phải thấy tên và phòng mới: " + profile);
            lan.await("status", m -> "An Mới".equals(m.get("agentName")), 3000);
            lan.send("type", "msg", "sessionId", s, "text", "còn đó không", "cid", "c1");
            an.await("message", m -> "còn đó không".equals(msgOf(m).get("text")), 3000);

            joinDepartment("khách tư vấn", "tu-van");
            an.expectNone("session_start", m -> true, 300);
            joinDepartment("khách bảo hành", "bao-hanh");
            an.await("session_start");
            server.stop();
            check(fileText(dir.resolve("db.json")).contains("An Mới"), "phải lưu xuống file");
        });

        test("39. Tra cứu chat đã kết thúc: lọc theo chữ, phòng, nhân viên, ngày; ẩn cuộc đang mở", () -> {
            ChatApp server = startServer(Files.createTempDirectory("chattest-tra-cuu"));
            Client an = login("An", "nv1", "matkhau1");
            Client ql = login("quản lý", "ql1", "matkhauql1");
            Client dao = Client.connect("Đào");
            register(dao, "Nguyễn Thị Đào");
            dao.send("type", "customer_join", "issue", "Lỗi thanh toán", "department", "tu-van");
            String s = (String) map(dao.await("joined").get("session")).get("id");
            an.await("session_start");
            String today = java.time.LocalDate.now().toString();
            String yesterday = java.time.LocalDate.now().minusDays(1).toString();

            ql.send("type", "chat_search", "from", today, "to", today);
            check(Json.num(ql.await("chat_results"), "total", -1) == 0, "cuộc đang mở không nằm trong tra cứu");
            ql.send("type", "chat_record", "sessionId", s);
            check(constants.Errors.RECORD_NOT_FOUND.equals(errorOf(ql)), "cuộc đang mở thì không mở kiểu tra cứu");
            an.send("type", "msg", "sessionId", s, "text", "Em kiểm tra nhé", "cid", "c1");
            an.send("type", "end_session", "sessionId", s);
            dao.await("status", m -> "ended".equals(m.get("status")), 3000);

            Object[][] cases = {
                {"dao", null, null, today, 1L}, {"THANH TOAN", null, null, today, 1L}, {"khach_", "tu-van", "nv1", today, 1L},
                {"không có", null, null, today, 0L}, {null, "ky-thuat", null, today, 0L}, {null, null, "nv2", today, 0L}, {null, null, null, yesterday, 0L},
            };
            for (Object[] one : cases) {
                ql.send("type", "chat_search", "text", one[0], "department", one[1], "agent", one[2], "from", yesterday, "to", one[3]);
                Map<String, Object> result = ql.await("chat_results");
                check(Json.num(result, "total", -1) == (Long) one[4], Arrays.toString(one) + " ra " + result.get("total"));
            }
            ql.send("type", "chat_search", "from", "30/12/2026", "to", today);
            check(constants.Errors.DATE_INVALID.equals(errorOf(ql)), "ngày sai dạng thì từ chối");
            ql.send("type", "chat_record", "sessionId", s);
            check(Json.stringify(ql.await("chat_record")).contains("Em kiểm tra nhé"), "phải đọc được tin nhắn");
            server.stop();
        });

        test("40. Báo cáo: đếm đúng cuộc được tiếp, bỏ hàng, lời nhắn; thời gian chờ, trả lời, điểm sao", () -> {
            ChatApp server = startServer(Files.createTempDirectory("chattest-bao-cao"));
            Client ql = login("quản lý", "ql1", "matkhauql1");
            Client lan = joinDepartment("Lan", "tu-van");
            Client bo = joinDepartment("bỏ hàng", "ky-thuat");
            bo.send("type", "end_session");
            Client nhan = joinDepartment("để lời nhắn", "ky-thuat");
            nhan.send("type", "leave_note", "contact", "0901", "text", "gọi lại");
            nhan.await("note_saved");
            Thread.sleep(300);
            Client an = login("An", "nv1", "matkhau1");
            String s = (String) map(an.await("session_start").get("session")).get("id");
            Thread.sleep(200);
            an.send("type", "msg", "sessionId", s, "text", "chào", "cid", "c1");
            an.send("type", "end_session", "sessionId", s);
            lan.await("status", m -> "ended".equals(m.get("status")), 3000);
            lan.send("type", "rate", "sessionId", s, "stars", 4, "comment", "nhiệt tình");
            lan.await("rated");

            String today = java.time.LocalDate.now().toString();
            String start = java.time.LocalDate.now().minusDays(6).toString();
            ql.send("type", "report", "from", start, "to", today);
            Map<String, Object> report = map(ql.await("report").get("report"));
            Map<String, Object> total = map(report.get("total"));
            check(Json.num(total, "total", 0) == 3 && Json.num(total, "served", 0) == 1 && Json.num(total, "missed", 0) == 1 && Json.num(total, "noted", 0) == 1, "đếm sai: " + total);
            long wait = Json.num(total, "avgWaitMs", 0), reply = Json.num(total, "avgReplyMs", 0);
            check(wait >= 300 && wait < 5000 && reply >= 200 && reply < 3000, "thời gian sai: chờ " + wait + ", trả lời " + reply);
            check(list(report.get("days")).size() == 7 && list(report.get("departments")).size() == 5 && list(report.get("agents")).size() == 6, "phải đủ dòng, kể cả dòng bằng 0");
            String text = Json.stringify(report);
            check(text.contains("nhiệt tình") && text.contains("\"ratingAvg\":4.0"), "phải có lời nhận xét và điểm sao");
            check(map(list(report.get("days")).get(0)).get("avgWaitMs") == null, "ngày không có khách thì để trống, không phải 0");
            for (String[] wrong : new String[][]{{today, start}, {"2020-01-01", today}}) {
                ql.send("type", "report", "from", wrong[0], "to", wrong[1]);
                check(constants.Errors.RANGE_INVALID.equals(errorOf(ql)), "khoảng ngày sai phải bị từ chối");
            }
            server.stop();
        });

        test("41. Nhật ký: ghi đúng người, đúng việc; việc bị từ chối thì không ghi; bật lại vẫn còn", () -> {
            Path dir = Files.createTempDirectory("chattest-nhat-ky");
            ChatApp server = startServer(dir);
            Client an = login("An", "nv1", "matkhau1");
            Client binh = login("Bình", "nv2", "matkhau2");
            joinDepartment("Lan", "tu-van");
            String s = (String) map(an.await("session_start").get("session")).get("id");
            Client ql = login("quản lý", "ql1", "matkhauql1");
            ql.send("type", "chat_watch", "sessionId", s);
            ql.await("chat_view");
            ql.send("type", "chat_assign", "sessionId", s, "to", "nv2");
            binh.await("session_start");
            ql.send("type", "chat_assign", "sessionId", s, "to", "nv2");
            errorOf(ql);
            ql.send("type", "agent_set_disabled", "username", "nv3", "disabled", true);
            ql.await("agent_saved");
            server.stop();

            ChatApp again = startServer(dir);
            Client back = login("quản lý", "ql1", "matkhauql1");
            back.send("type", "audit");
            List<Object> rows = list(back.await("audit").get("items"));
            check(rows.size() == 3, "phải có đúng 3 dòng: " + rows);
            check(String.valueOf(map(rows.get(0)).get("text")).startsWith("Khóa tài khoản Lê Minh Châu"), "mới nhất phải đứng đầu: " + rows.get(0));
            check("Giao khách Lan từ Nguyễn Văn An sang Trần Thị Bình".equals(map(rows.get(1)).get("text")), "sai dòng giao khách: " + rows.get(1));
            check("ql1".equals(map(rows.get(2)).get("username")), "phải ghi ai làm");
            again.stop();
        });

        test("42. Phòng ban: thêm, đổi tên, ẩn; phòng ẩn không nhận khách mới, cuộc cũ vẫn chạy", () -> {
            Path dir = Files.createTempDirectory("chattest-phong");
            ChatApp server = startServer(dir);
            Client chau = login("Châu", "nv3", "matkhau3");
            Client ql = login("quản lý", "ql1", "matkhauql1");
            Client lan = joinDepartment("Lan", "ky-thuat");
            String s = (String) map(chau.await("session_start").get("session")).get("id");

            ql.send("type", "department_create", "name", "Đổi trả");
            chau.await("departments", m -> Json.stringify(m).contains("\"id\":\"doi-tra\""), 3000);
            ql.send("type", "department_create", "name", "doi TRA");
            check(constants.Errors.DEPARTMENT_TAKEN.equals(errorOf(ql)), "trùng tên thì từ chối");
            ql.send("type", "department_rename", "id", "doi-tra", "name", "Đổi và trả hàng");
            chau.await("departments", m -> Json.stringify(m).contains("Đổi và trả hàng"), 3000);
            ql.send("type", "department_hide", "id", "ky-thuat", "hidden", true);
            chau.await("departments", m -> Json.stringify(m).contains("\"hidden\":true"), 3000);

            Client minh = Client.connect("Minh");
            register(minh, "Minh");
            minh.send("type", "departments");
            check(!Json.stringify(minh.await("departments")).contains("ky-thuat"), "khách mới không thấy phòng đã ẩn");
            minh.send("type", "customer_join", "issue", "x", "department", "ky-thuat");
            check(constants.Errors.DEPARTMENT_INVALID.equals(errorOf(minh)), "khách mới không vào được phòng đã ẩn");
            lan.send("type", "departments");
            check(Json.stringify(lan.await("departments")).contains("ky-thuat"), "Lan đang chat ở đó thì vẫn thấy");
            lan.send("type", "msg", "sessionId", s, "text", "vẫn chat", "cid", "c1");
            chau.await("message", m -> "vẫn chat".equals(msgOf(m).get("text")), 3000);

            for (String id : new String[]{"tu-van", "thanh-toan", "bao-hanh", "khieu-nai"}) {
                ql.send("type", "department_hide", "id", id, "hidden", true);
                ql.await("saved", m -> String.valueOf(m.get("message")).contains("ẩn"), 3000);
            }
            ql.send("type", "department_hide", "id", "doi-tra", "hidden", true);
            check(constants.Errors.LAST_DEPARTMENT.equals(errorOf(ql)), "phải còn ít nhất một phòng");
            server.stop();
            ChatApp again = startServer(dir);
            Client back = Client.connect("Minh vào lại");
            back.send("type", "departments");
            check(list(back.await("departments").get("items")).size() == 1, "bật lại vẫn phải ẩn");
            again.stop();
        });

        test("43. Giờ làm việc và câu mẫu: đúng ngày giờ, dữ liệu sai bị chặn, nhân viên thấy ngay", () -> {
            entities.WorkHours hours = new entities.WorkHours();
            java.time.LocalDateTime monday = java.time.LocalDateTime.of(2026, 12, 28, 8, 0);
            check(services.HoursService.isOpen(hours, monday.plusDays(6)), "chưa bật thì lúc nào cũng mở");
            hours.enabled = true;
            check(services.HoursService.isOpen(hours, monday), "8:00 thứ Hai là mở");
            check(!services.HoursService.isOpen(hours, monday.minusMinutes(1)), "7:59 chưa mở");
            check(!services.HoursService.isOpen(hours, monday.withHour(17).withMinute(30)), "17:30 là đóng");
            check(!services.HoursService.isOpen(hours, monday.plusDays(5)), "thứ Bảy nghỉ");

            ChatApp server = startServer(Files.createTempDirectory("chattest-gio-lam"));
            Client an = login("An", "nv1", "matkhau1");
            check(list(an.await("templates").get("items")).size() == 4, "có sẵn 4 câu mẫu");
            Client ql = login("quản lý", "ql1", "matkhauql1");
            Object[][] wrong = {
                {"", "08:00", "17:00", constants.Errors.DAYS_INVALID}, {"8", "08:00", "17:00", constants.Errors.DAYS_INVALID},
                {"1", "8:00", "17:00", constants.Errors.TIME_INVALID}, {"1", "17:00", "08:00", constants.Errors.HOURS_INVALID},
            };
            for (Object[] one : wrong) {
                ql.send("type", "hours_save", "enabled", true, "days", one[0], "open", one[1], "close", one[2]);
                check(one[3].equals(errorOf(ql)), Arrays.toString(one) + " phải bị từ chối");
            }
            // Chỉ mở đúng một ngày khác hôm nay, nên bây giờ chắc chắn ngoài giờ
            int otherDay = java.time.LocalDate.now().plusDays(3).getDayOfWeek().getValue();
            ql.send("type", "hours_save", "enabled", true, "days", "" + otherDay, "open", "08:00", "close", "17:00");
            ql.await("saved");
            Client lan = joinDepartment("Lan", "tu-van");
            lan.send("type", "departments");
            Map<String, Object> view = map(lan.await("departments", m -> m.containsKey("hours"), 3000).get("hours"));
            check(Boolean.FALSE.equals(view.get("open")) && String.valueOf(view.get("text")).startsWith("08:00 - 17:00"), "khách phải biết đang ngoài giờ: " + view);
            an.await("session_start"); // An vẫn ngồi trực thì vẫn nhận khách

            ql.send("type", "template_save", "title", "Bảo hành", "text", "Dòng 1\nDòng 2");
            Map<String, Object> added = map(list(an.await("templates").get("items")).get(4));
            check("Dòng 1\nDòng 2".equals(added.get("text")), "giữ chỗ xuống dòng");
            ql.send("type", "template_save", "id", added.get("id"), "title", "Sửa", "text", "mới");
            an.await("templates", m -> Json.stringify(m).contains("\"title\":\"Sửa\""), 3000);
            ql.send("type", "template_remove", "id", added.get("id"));
            check(list(an.await("templates").get("items")).size() == 4, "xóa thì nhân viên hết thấy");
            ql.send("type", "template_remove", "id", added.get("id"));
            check(constants.Errors.TEMPLATE_NOT_FOUND.equals(errorOf(ql)), "xóa lần hai thì báo không còn");
            server.stop();
        });

        test("44. Chặn khách: đóng mọi cuộc, đá ra ngay, không vào lại được tới khi bỏ chặn", () -> {
            Path dir = Files.createTempDirectory("chattest-chan");
            ChatApp server = startServer(dir);
            Client an = login("An", "nv1", "matkhau1");
            Client ql = login("quản lý", "ql1", "matkhauql1");
            Client spam = Client.connect("spam");
            String spamToken = register(spam, "Kẻ spam");
            String username = "khach_" + accounts;
            for (String department : new String[]{"tu-van", "ky-thuat"}) {
                spam.send("type", "customer_join", "issue", "mua ngay", "department", department);
                spam.await("joined");
            }
            an.await("session_start");
            ql.send("type", "customer_block", "username", username, "reason", " ");
            check(constants.Errors.BLOCK_REASON_INVALID.equals(errorOf(ql)), "phải có lý do");
            ql.send("type", "customer_block", "username", "nv1", "reason", "x");
            check(constants.Errors.CUSTOMER_INVALID.equals(errorOf(ql)), "không chặn được nhân viên bằng lệnh này");
            ql.clear();
            ql.send("type", "customer_block", "username", username, "reason", "gửi quảng cáo");
            spam.await("logged_out");
            an.await("session_ended");
            check(Json.stringify(ql.await("blocked_customers")).contains("gửi quảng cáo"), "quản lý thấy trong danh sách chặn");
            ql.await("queue", m -> list(m.get("items")).isEmpty(), 3000);
            server.stop();

            ChatApp again = startServer(dir);
            Client back = Client.connect("spam vào lại");
            back.send("type", "resume", "token", spamToken);
            back.await("resume_failed");
            back.send("type", "login", "username", username, "password", "sai-mat-khau");
            check(constants.Errors.LOGIN_WRONG.equals(back.await("login_error", m -> true, 5000).get("message")), "sai mật khẩu thì không lộ là bị chặn");
            back.send("type", "login", "username", username, "password", CUSTOMER_PASSWORD);
            check(constants.Errors.CUSTOMER_BLOCKED.equals(back.await("login_error", m -> true, 5000).get("message")), "đúng mật khẩu thì báo bị chặn");
            Client boss = login("quản lý", "ql1", "matkhauql1");
            boss.send("type", "customer_unblock", "username", username);
            check(list(boss.await("blocked_customers").get("items")).isEmpty(), "bỏ chặn thì hết trong danh sách");
            customerLogin(Client.connect("được bỏ chặn"), username, CUSTOMER_PASSWORD);
            again.stop();
        });

        test("45. Quản lý can thiệp: nhắn riêng cho nhân viên khách không thấy; tiếp quản thì quản lý nhắn thay nhân viên", () -> {
            Path dir = Files.createTempDirectory("chattest-can-thiep");
            ChatApp server = new ChatApp(0, dir, Paths.get("web-dist"));
            server.start();
            port = server.getPort();

            Client an = Client.connect("An");
            loginToken(an, "nv1", "matkhau1");
            Client ql = Client.connect("Quản lý");
            String qlToken = loginToken(ql, "ql1", "matkhauql1");
            Client lan = Client.connect("Lan");
            String lanToken = register(lan, "Lan");
            lan.send("type", "customer_join", "issue", "muốn gặp cấp trên", "department", "tu-van");
            String sessionId = (String) map(lan.await("joined").get("session")).get("id");
            an.await("session_start");

            // Chưa tiếp quản: quản lý không nhắn thay được, kể cả gửi ảnh
            ql.send("type", "msg", "sessionId", sessionId, "text", "chen ngang");
            check(constants.Errors.NOT_YOUR_SESSION.equals(ql.await("error").get("message")), "chưa tiếp quản thì không nhắn được");
            check(upload(qlToken, sessionId, "image/png", fakePng(500), null).statusCode() == 403, "chưa tiếp quản thì không gửi ảnh được");

            // Nhắn riêng: nhân viên và quản lý đang xem nhận được, khách thì không
            ql.send("type", "chat_watch", "sessionId", sessionId);
            ql.await("chat_view");
            String secret = "Em xin lỗi khách trước rồi giảm 10% nhé";
            ql.send("type", "chat_whisper", "sessionId", sessionId, "text", secret, "cid", "noi-bo-1");
            Map<String, Object> whisper = msgOf(an.await("message", m -> secret.equals(msgOf(m).get("text")), 3000));
            check(Boolean.TRUE.equals(whisper.get("internal")) && "manager".equals(whisper.get("from")) && "Đỗ Mai Lan".equals(whisper.get("name")), "tin nội bộ sai: " + whisper);
            ql.await("message", m -> secret.equals(msgOf(m).get("text")), 3000);
            lan.expectNone("message", m -> secret.equals(msgOf(m).get("text")), 500);
            ql.send("type", "chat_whisper", "sessionId", sessionId, "text", secret, "cid", "noi-bo-1");
            an.expectNone("message", m -> secret.equals(msgOf(m).get("text")), 300); // gửi lại cùng mã thì bỏ qua
            ql.send("type", "chat_whisper", "sessionId", sessionId, "text", "");
            check(constants.Errors.MESSAGE_EMPTY.equals(ql.await("error").get("message")), "tin nội bộ trống phải bị chặn");

            // Khách tải lại trang cũng không thấy; nhân viên tải lại thì vẫn thấy
            Client lanAgain = Client.connect("Lan tải lại");
            lanAgain.send("type", "resume", "token", lanToken);
            check(!Json.stringify(lanAgain.await("state")).contains(secret), "khách tải lại không được thấy tin nội bộ");
            Client anAgain = Client.connect("An tải lại");
            Map<String, Object> desk = map(loginTokenDesk(anAgain, "nv1", "matkhau1"));
            check(Json.stringify(desk).contains(secret), "nhân viên tải lại vẫn thấy tin nội bộ");
            an = anAgain;

            // Tiếp quản: nhân viên cũ mất cuộc chat, khách thấy quản lý nhận, quản lý nhắn được
            ql.send("type", "chat_take_over", "sessionId", sessionId);
            check(String.valueOf(an.await("session_removed", m -> sessionId.equals(m.get("sessionId")), 3000).get("reason")).contains("tiếp quản"), "nhân viên phải được báo đã bị tiếp quản");
            lanAgain.await("status", m -> "Đỗ Mai Lan".equals(m.get("agentName")), 3000);
            lanAgain.await("message", m -> String.valueOf(msgOf(m).get("text")).contains("Quản lý Đỗ Mai Lan đã tiếp nhận"), 3000);
            Map<String, Object> view = map(ql.await("chat_view", m -> "ql1".equals(map(m.get("session")).get("agent")), 3000).get("session"));
            check(Json.stringify(view).contains(secret), "quản lý vẫn thấy tin nội bộ sau khi tiếp quản");
            ql.send("type", "chat_take_over", "sessionId", sessionId);
            check(constants.Errors.ALREADY_TAKEN_OVER.equals(ql.await("error").get("message")), "tiếp quản lần hai phải báo đã là của mình");

            ql.send("type", "msg", "sessionId", sessionId, "text", "Chào anh chị, tôi là quản lý", "cid", "ql-1");
            Map<String, Object> fromManager = msgOf(lanAgain.await("message", m -> "Chào anh chị, tôi là quản lý".equals(msgOf(m).get("text")), 3000));
            check("agent".equals(fromManager.get("from")) && "Đỗ Mai Lan".equals(fromManager.get("name")), "khách thấy tin của quản lý như của người phụ trách: " + fromManager);
            check(upload(qlToken, sessionId, "image/png", fakePng(500), "ql-anh").statusCode() == 200, "đã tiếp quản thì gửi ảnh được");
            an.send("type", "msg", "sessionId", sessionId, "text", "nhân viên cũ nhắn tiếp");
            check(constants.Errors.NOT_YOUR_SESSION.equals(an.await("error").get("message")), "nhân viên cũ không còn nhắn được");

            lanAgain.send("type", "chat_whisper", "sessionId", sessionId, "text", "x");
            check(constants.Errors.NO_PERMISSION.equals(lanAgain.await("error").get("message")), "khách không gọi được lệnh nội bộ");

            // Quản lý kết thúc; bật lại server: tin nội bộ còn cho nhân viên/quản lý, vẫn giấu khách
            ql.send("type", "end_session", "sessionId", sessionId);
            lanAgain.await("status", m -> "ended".equals(m.get("status")), 3000);
            server.stop();
            ChatApp again = new ChatApp(0, dir, Paths.get("web-dist"));
            again.start();
            port = again.getPort();
            Client lanBack = Client.connect("Lan sau khi bật lại");
            lanBack.send("type", "resume", "token", lanToken);
            lanBack.await("customer_ok");
            lanBack.send("type", "history", "department", "tu-van");
            String history = Json.stringify(lanBack.await("history"));
            check(history.contains("tôi là quản lý") && !history.contains(secret), "lịch sử của khách có tin quản lý nhưng không có tin nội bộ");
            Client qlBack = Client.connect("Quản lý sau khi bật lại");
            loginToken(qlBack, "ql1", "matkhauql1");
            qlBack.send("type", "chat_record", "sessionId", sessionId);
            check(Json.stringify(qlBack.await("chat_record", m -> true, 3000)).contains(secret), "quản lý tra cứu lại vẫn thấy tin nội bộ");
            again.stop();
        });

        test("46. Thông báo cho nhân viên và nhắc bỏ quên khách: đúng người nhận, biết ai đã đọc, nhắc đúng một lần", () -> {
            Path dir = Files.createTempDirectory("chattest-thong-bao");
            ChatApp server = new ChatApp(0, dir, Paths.get("web-dist"));
            server.start();
            port = server.getPort();
            long normalRemind = Config.replyRemindMs;
            long normalEscalate = Config.replyEscalateMs;
            Config.replyRemindMs = 1500;
            Config.replyEscalateMs = 3000;
            try {
                Client an = Client.connect("An");
                loginToken(an, "nv1", "matkhau1");
                Client binh = Client.connect("Bình");
                loginToken(binh, "nv2", "matkhau2");
                Client kyThuat = Client.connect("Kỹ thuật");
                loginToken(kyThuat, "nv3", "matkhau3");
                Client ql = Client.connect("Quản lý");
                loginToken(ql, "ql1", "matkhauql1");

                // Gửi cho phòng Tư vấn: An, Bình nhận; Kỹ thuật không
                ql.send("type", "announce", "target", "department", "targetId", "tu-van", "text", "Chiều nay họp ca lúc 17h");
                ql.await("saved", m -> "announcement".equals(m.get("kind")), 3000);
                Map<String, Object> forAn = an.await("announcements", m -> Json.stringify(m).contains("họp ca"), 3000);
                String announcementId = (String) map(list(forAn.get("items")).get(0)).get("id");
                check(Boolean.FALSE.equals(map(list(forAn.get("items")).get(0)).get("read")), "mới nhận thì chưa đọc");
                binh.await("announcements", m -> Json.stringify(m).contains("họp ca"), 3000);
                kyThuat.expectNone("announcements", m -> Json.stringify(m).contains("họp ca"), 300);
                Map<String, Object> sent = map(list(ql.await("sent_announcements", m -> Json.stringify(m).contains("họp ca"), 3000).get("items")).get(0));
                check("Phòng Tư vấn".equals(sent.get("targetLabel")) && Json.num(sent, "total", 0) == 2 && list(sent.get("readNames")).isEmpty(), "quản lý phải thấy 0/2 đã đọc: " + sent);

                // An đọc: quản lý thấy 1/2; Kỹ thuật đánh dấu thông báo không phải của mình thì bị từ chối
                an.send("type", "announcement_read", "id", announcementId);
                Map<String, Object> afterRead = map(list(ql.await("sent_announcements", m -> Json.stringify(m).contains("\"readNames\":[\"Nguyễn Văn An\"]"), 3000).get("items")).get(0));
                check(list(afterRead.get("unreadNames")).contains("Trần Thị Bình"), "Bình vẫn chưa đọc: " + afterRead);
                an.await("announcements", m -> Json.stringify(m).contains("\"read\":true"), 3000);
                kyThuat.send("type", "announcement_read", "id", announcementId);
                check(constants.Errors.ANNOUNCEMENT_NOT_FOUND.equals(kyThuat.await("error").get("message")), "không phải người nhận thì không đánh dấu được");

                // Gửi cho một người, gửi sai đích, nội dung trống
                ql.send("type", "announce", "target", "agent", "targetId", "nv3", "text", "Bạn trực thay ca tối nhé");
                kyThuat.await("announcements", m -> Json.stringify(m).contains("trực thay"), 3000);
                an.expectNone("announcements", m -> Json.stringify(m).contains("trực thay"), 300);
                ql.send("type", "announce", "target", "everyone", "text", "x");
                check(constants.Errors.ANNOUNCEMENT_TARGET_INVALID.equals(ql.await("error").get("message")), "đích sai phải bị chặn");
                ql.send("type", "announce", "target", "agent", "targetId", "khong-co", "text", "x");
                check(constants.Errors.ANNOUNCEMENT_NO_ONE.equals(ql.await("error").get("message")), "không ai nhận phải báo lỗi");
                ql.send("type", "announce", "target", "all", "text", "  ");
                check(constants.Errors.ANNOUNCEMENT_INVALID.equals(ql.await("error").get("message")), "nội dung trống phải bị chặn");

                // Nhắc bỏ quên khách: khách nhắn, nhân viên im -> nhắc nhân viên rồi báo quản lý, mỗi mức một lần
                Client lan = Client.connect("Lan");
                register(lan, "Lan");
                lan.send("type", "customer_join", "issue", "giúp tôi với", "department", "tu-van");
                String sessionId = (String) map(lan.await("joined").get("session")).get("id");
                Client owner = an;
                Map<String, Object> started = null;
                for (Client candidate : new Client[]{an, binh}) {
                    try {
                        started = candidate.await("session_start", m -> sessionId.equals(map(m.get("session")).get("id")), 1500);
                        owner = candidate;
                        break;
                    } catch (AssertionError e) {
                        // người kia nhận
                    }
                }
                check(started != null, "phải có người nhận khách");
                Map<String, Object> reminder = owner.await("reply_reminder", m -> sessionId.equals(m.get("sessionId")), 4000);
                check("Lan".equals(reminder.get("customerName")), "nhắc đúng khách: " + reminder);
                Map<String, Object> overdue = ql.await("reply_overdue", m -> sessionId.equals(m.get("sessionId")), 4000);
                check(overdue.get("agentName") != null, "quản lý phải biết nhân viên nào: " + overdue);
                ql.await("active_chats", m -> Json.stringify(m).contains("\"overdue\":true"), 3000);
                owner.expectNone("reply_reminder", m -> sessionId.equals(m.get("sessionId")), 1500); // không nhắc lặp

                // Nhân viên trả lời: hết đỏ; khách nhắn tiếp thì được nhắc lại từ đầu
                owner.send("type", "msg", "sessionId", sessionId, "text", "Dạ em đây");
                ql.await("active_chats", m -> Json.stringify(m).contains("\"overdue\":false"), 3000);
                lan.send("type", "msg", "sessionId", sessionId, "text", "Tôi hỏi tiếp nhé", "cid", "lan-2");
                owner.await("reply_reminder", m -> sessionId.equals(m.get("sessionId")), 4000);
                server.stop();

                // Bật lại server: thông báo và trạng thái đã đọc còn nguyên, số lần bị nhắc được lưu
                ChatApp again = new ChatApp(0, dir, Paths.get("web-dist"));
                again.start();
                port = again.getPort();
                Client anBack = Client.connect("An sau khi bật lại");
                loginTokenDesk(anBack, "nv1", "matkhau1");
                check(Json.stringify(anBack.await("announcements", m -> true, 3000)).contains("\"read\":true"), "trạng thái đã đọc phải còn");
                String db = fileText(dir.resolve("db.json"));
                check(db.contains("\"reminders\":2"), "số lần bị nhắc phải được lưu");
                again.stop();
            } finally {
                Config.replyRemindMs = normalRemind;
                Config.replyEscalateMs = normalEscalate;
            }
        });

        test("47. Bot hỏi đáp: khách đang chờ hỏi câu thường gặp thì bot trả lời, mỗi câu một lần; có nhân viên thì bot im", () -> {
            Path dir = Files.createTempDirectory("chattest-bot");
            ChatApp server = new ChatApp(0, dir, Paths.get("web-dist"));
            server.start();
            port = server.getPort();
            Client ql = Client.connect("Quản lý");
            loginToken(ql, "ql1", "matkhauql1");
            check(Json.stringify(ql.await("faqs", m -> true, 3000)).contains("mật khẩu"), "lần đầu chạy phải có câu hỏi mẫu");

            // Không ai trực: vấn đề ban đầu đã khớp từ khóa -> bot trả lời ngay
            Client lan = Client.connect("Lan");
            register(lan, "Lan");
            lan.send("type", "customer_join", "issue", "Làm sao ĐỔI MẬT KHẨU vậy?", "department", "tu-van");
            String sessionId = (String) map(lan.await("joined").get("session")).get("id");
            Map<String, Object> bot = msgOf(lan.await("message", m -> "bot".equals(msgOf(m).get("from")), 3000));
            check("Trợ lý tự động".equals(bot.get("name")) && String.valueOf(bot.get("text")).contains("Đổi mật khẩu"), "bot phải trả lời câu mật khẩu: " + bot);

            // Hỏi lại câu đó: không lặp; câu không liên quan: im; câu khác có từ khóa: trả lời; cụ thể hơn thắng
            lan.send("type", "msg", "sessionId", sessionId, "text", "quên mật khẩu thì sao", "cid", "b1");
            lan.send("type", "msg", "sessionId", sessionId, "text", "hôm nay trời đẹp nhỉ", "cid", "b2");
            lan.expectNone("message", m -> "bot".equals(msgOf(m).get("from")), 800);
            lan.send("type", "msg", "sessionId", sessionId, "text", "Phí ship về Đà Nẵng bao nhiêu?", "cid", "b3");
            Map<String, Object> ship = msgOf(lan.await("message", m -> "bot".equals(msgOf(m).get("from")), 3000));
            check(String.valueOf(ship.get("text")).contains("miễn phí giao hàng"), "phải trả lời câu phí ship: " + ship);

            // Quản lý thêm câu mới -> dùng được ngay; sửa, xóa; nhập thiếu bị chặn
            ql.send("type", "faq_save", "keywords", "bảo hành, bảo hành bao lâu", "answer", "Sản phẩm bảo hành 12 tháng.");
            ql.await("saved", m -> "faq".equals(m.get("kind")), 3000);
            lan.send("type", "msg", "sessionId", sessionId, "text", "Bảo hành bao lâu ạ", "cid", "b4");
            check(String.valueOf(msgOf(lan.await("message", m -> "bot".equals(msgOf(m).get("from")), 3000)).get("text")).contains("12 tháng"), "câu quản lý vừa thêm phải dùng được");
            ql.send("type", "faq_save", "keywords", "", "answer", "x");
            check(constants.Errors.FAQ_KEYWORDS_INVALID.equals(ql.await("error").get("message")), "thiếu từ khóa phải bị chặn");
            ql.send("type", "faq_remove", "id", "khong-co");
            check(constants.Errors.FAQ_NOT_FOUND.equals(ql.await("error").get("message")), "xóa câu không có phải báo lỗi");

            // Có nhân viên nhận khách rồi thì bot im
            Client an = Client.connect("An");
            loginToken(an, "nv1", "matkhau1");
            an.await("session_start", m -> sessionId.equals(map(m.get("session")).get("id")), 3000);
            lan.send("type", "msg", "sessionId", sessionId, "text", "đơn hàng của tôi đâu", "cid", "b5");
            an.await("message", m -> "đơn hàng của tôi đâu".equals(msgOf(m).get("text")), 3000);
            lan.expectNone("message", m -> "bot".equals(msgOf(m).get("from")), 800);

            // Khách mới, có nhân viên rảnh ngay lúc vào: bot không chen vào
            Client minh = Client.connect("Minh");
            register(minh, "Minh");
            minh.send("type", "customer_join", "issue", "kiểm tra đơn hàng giúp", "department", "tu-van");
            minh.await("joined");
            minh.expectNone("message", m -> "bot".equals(msgOf(m).get("from")), 800);
            server.stop();

            // Bật lại: câu hỏi quản lý thêm còn nguyên
            ChatApp again = new ChatApp(0, dir, Paths.get("web-dist"));
            again.start();
            port = again.getPort();
            Client qlBack = Client.connect("Quản lý sau khi bật lại");
            loginToken(qlBack, "ql1", "matkhauql1");
            check(Json.stringify(qlBack.await("faqs", m -> true, 3000)).contains("12 tháng"), "câu hỏi thường gặp phải được lưu");
            again.stop();
        });

        test("48. Gỡ tin: quản lý gỡ tin vi phạm của ai cũng được, hai bên thấy đã bị gỡ; người gửi chỉ thu hồi trong hạn", () -> {
            Path dir = Files.createTempDirectory("chattest-go-tin");
            ChatApp server = new ChatApp(0, dir, Paths.get("web-dist"));
            server.start();
            port = server.getPort();
            long normalRecall = Config.recallLimitMs;
            try {
                Client an = Client.connect("An");
                String anToken = loginToken(an, "nv1", "matkhau1");
                Client ql = Client.connect("Quản lý");
                loginToken(ql, "ql1", "matkhauql1");
                Client lan = Client.connect("Lan");
                String lanToken = register(lan, "Lan");
                lan.send("type", "customer_join", "issue", "hỏi giá", "department", "tu-van");
                String sessionId = (String) map(lan.await("joined").get("session")).get("id");
                an.await("session_start");

                // Khách gửi tin vi phạm kèm ảnh, nhân viên gửi một tin
                lan.send("type", "msg", "sessionId", sessionId, "text", "nội dung vi phạm", "cid", "x1");
                long badId = Json.num(msgOf(an.await("message", m -> "nội dung vi phạm".equals(msgOf(m).get("text")), 3000)), "id", 0);
                upload(lanToken, sessionId, "image/png", fakePng(800), "x-anh");
                Map<String, Object> photo = msgOf(an.await("message", m -> msgOf(m).get("attachment") != null, 3000));
                String fileId = (String) map(photo.get("attachment")).get("id");
                an.send("type", "msg", "sessionId", sessionId, "text", "Dạ em kiểm tra", "cid", "x2");
                long agentMsgId = Json.num(msgOf(lan.await("message", m -> "Dạ em kiểm tra".equals(msgOf(m).get("text")), 3000)), "id", 0);

                // Quản lý gỡ tin của khách: hai bên nhận tin đã bị gỡ, nội dung hết hẳn
                ql.send("type", "message_remove", "sessionId", sessionId, "messageId", badId);
                Map<String, Object> removed = msgOf(lan.await("message_changed", m -> Json.num(msgOf(m), "id", 0) == badId, 3000));
                check("manager".equals(removed.get("removedBy")) && Boolean.TRUE.equals(removed.get("recalled")) && "".equals(removed.get("text")), "tin phải bị gỡ: " + removed);
                an.await("message_changed", m -> Json.num(msgOf(m), "id", 0) == badId, 3000);
                // Gỡ ảnh: file bị xóa khỏi ổ đĩa
                ql.send("type", "message_remove", "sessionId", sessionId, "messageId", Json.num(photo, "id", 0));
                an.await("message_changed", m -> Json.num(msgOf(m), "id", 0) == Json.num(photo, "id", 0), 3000);
                check(download(anToken, fileId).statusCode() == 404 && !Files.exists(dir.resolve("uploads").resolve(fileId)), "ảnh bị gỡ phải bị xóa");
                // Gỡ tin của nhân viên cũng được; gỡ lại tin đã gỡ, dòng hệ thống, mã lạ thì báo không còn
                ql.send("type", "message_remove", "sessionId", sessionId, "messageId", agentMsgId);
                lan.await("message_changed", m -> Json.num(msgOf(m), "id", 0) == agentMsgId, 3000);
                for (long wrongId : new long[]{badId, 1, 9999}) {
                    ql.send("type", "message_remove", "sessionId", sessionId, "messageId", wrongId);
                    check(constants.Errors.MESSAGE_NOT_FOUND.equals(ql.await("error").get("message")), "gỡ tin không hợp lệ phải báo lỗi: " + wrongId);
                }
                ql.send("type", "audit");
                check(Json.stringify(ql.await("audit", m -> true, 3000)).contains("Gỡ tin nhắn của Lan"), "gỡ tin phải ghi nhật ký");

                // Thu hồi quá hạn bị chặn, trong hạn vẫn được
                lan.send("type", "msg", "sessionId", sessionId, "text", "tin cũ", "cid", "x3");
                long oldId = Json.num(msgOf(an.await("message", m -> "tin cũ".equals(msgOf(m).get("text")), 3000)), "id", 0);
                Config.recallLimitMs = 500;
                Thread.sleep(700);
                lan.send("type", "recall", "sessionId", sessionId, "messageId", oldId);
                check(constants.Errors.RECALL_TOO_LATE.equals(lan.await("error").get("message")), "quá hạn thì không thu hồi được");
                Config.recallLimitMs = normalRecall;
                lan.send("type", "recall", "sessionId", sessionId, "messageId", oldId);
                Map<String, Object> recalled = msgOf(an.await("message_changed", m -> Json.num(msgOf(m), "id", 0) == oldId, 3000));
                check(recalled.get("removedBy") == null, "người gửi tự thu hồi thì không có removedBy: " + recalled);

                // Cuộc đã kết thúc vẫn gỡ được (sau khi đọc lại ở mục Tra cứu); bật lại server vẫn là "đã bị gỡ"
                lan.send("type", "msg", "sessionId", sessionId, "text", "câu cuối", "cid", "x4");
                long lastId = Json.num(msgOf(an.await("message", m -> "câu cuối".equals(msgOf(m).get("text")), 3000)), "id", 0);
                an.send("type", "end_session", "sessionId", sessionId);
                lan.await("status", m -> "ended".equals(m.get("status")), 3000);
                ql.send("type", "message_remove", "sessionId", sessionId, "messageId", lastId);
                lan.await("message_changed", m -> Json.num(msgOf(m), "id", 0) == lastId, 3000);
                server.stop();
                ChatApp again = new ChatApp(0, dir, Paths.get("web-dist"));
                again.start();
                port = again.getPort();
                Client lanBack = Client.connect("Lan sau khi bật lại");
                lanBack.send("type", "resume", "token", lanToken);
                lanBack.await("customer_ok");
                lanBack.send("type", "history", "department", "tu-van");
                String history = Json.stringify(lanBack.await("history"));
                check(!history.contains("nội dung vi phạm") && history.contains("\"removedBy\":\"manager\""), "tin bị gỡ phải còn là đã gỡ sau khi bật lại");
                again.stop();
            } finally {
                Config.recallLimitMs = normalRecall;
            }
        });

        test("49. Báo cáo chi tiết: thời gian xử lý, số lần bị nhắc, theo nhân viên và phòng; quản lý tiếp quản có dòng riêng", () -> {
            Path dir = Files.createTempDirectory("chattest-bao-cao");
            ChatApp server = new ChatApp(0, dir, Paths.get("web-dist"));
            server.start();
            port = server.getPort();
            long normalRemind = Config.replyRemindMs;
            Config.replyRemindMs = 1000;
            try {
                Client an = Client.connect("An");
                loginToken(an, "nv1", "matkhau1");
                Client ql = Client.connect("Quản lý");
                loginToken(ql, "ql1", "matkhauql1");

                // Cuộc 1: An để khách chờ tới mức bị nhắc, rồi trả lời và kết thúc
                Client lan = Client.connect("Lan");
                register(lan, "Lan");
                lan.send("type", "customer_join", "issue", "cần hỗ trợ", "department", "tu-van");
                String first = (String) map(lan.await("joined").get("session")).get("id");
                an.await("session_start", m -> first.equals(map(m.get("session")).get("id")), 3000);
                an.await("reply_reminder", m -> first.equals(m.get("sessionId")), 4000);
                an.send("type", "msg", "sessionId", first, "text", "Dạ em đây", "cid", "r1");
                Thread.sleep(300);
                an.send("type", "end_session", "sessionId", first);
                lan.await("status", m -> "ended".equals(m.get("status")), 3000);

                // Cuộc 2: quản lý tiếp quản rồi kết thúc
                Client minh = Client.connect("Minh");
                register(minh, "Minh");
                minh.send("type", "customer_join", "issue", "muốn gặp quản lý", "department", "tu-van");
                String second = (String) map(minh.await("joined").get("session")).get("id");
                an.await("session_start", m -> second.equals(map(m.get("session")).get("id")), 3000);
                ql.send("type", "chat_take_over", "sessionId", second);
                minh.await("status", m -> "Đỗ Mai Lan".equals(m.get("agentName")), 3000);
                ql.send("type", "msg", "sessionId", second, "text", "Tôi là quản lý", "cid", "r2");
                ql.send("type", "end_session", "sessionId", second);
                minh.await("status", m -> "ended".equals(m.get("status")), 3000);

                String today = java.time.LocalDate.now().toString();
                ql.send("type", "report", "from", today, "to", today);
                Map<String, Object> report = map(ql.await("report", m -> true, 3000).get("report"));
                Map<String, Object> total = map(report.get("total"));
                check(Json.num(total, "total", 0) == 2 && Json.num(total, "reminders", 0) >= 1, "tổng kỳ phải có 2 cuộc và số lần bị nhắc: " + total);
                check(total.get("avgHandleMs") != null && Json.num(total, "maxHandleMs", 0) >= Json.num(total, "avgHandleMs", 0), "phải có thời gian xử lý trung bình và lâu nhất: " + total);

                Map<String, Object> anRow = null;
                Map<String, Object> managerRow = null;
                for (Object o : list(report.get("agents"))) {
                    Map<String, Object> row = map(o);
                    if ("nv1".equals(row.get("id"))) anRow = row;
                    if ("ql1".equals(row.get("id"))) managerRow = row;
                }
                check(anRow != null && Json.num(anRow, "total", 0) == 1 && Json.num(anRow, "reminders", 0) >= 1 && anRow.get("avgHandleMs") != null, "dòng của An sai: " + anRow);
                check(managerRow != null && "Đỗ Mai Lan (quản lý)".equals(managerRow.get("name")) && Json.num(managerRow, "total", 0) == 1, "quản lý tiếp quản phải có dòng riêng: " + managerRow);

                Map<String, Object> room = null;
                for (Object o : list(report.get("departments"))) {
                    if ("tu-van".equals(map(o).get("id"))) room = map(o);
                }
                check(room != null && Json.num(room, "reminders", 0) >= 1 && room.get("avgHandleMs") != null, "phòng Tư vấn phải có số liệu mới: " + room);
            } finally {
                Config.replyRemindMs = normalRemind;
                server.stop();
            }
        });

        srv14.stop();

        System.out.println();
        System.out.println("========== KẾT QUẢ ==========");
        for (String line : report) System.out.println(line);
        System.out.println("Tổng: " + passed + " đạt, " + failed + " trượt");
        System.exit(failed == 0 ? 0 : 1);
    }
}
