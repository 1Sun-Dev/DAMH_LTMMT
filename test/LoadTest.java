import configs.Config;
import utils.Json;
import utils.Log;
import utils.PasswordUtil;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

/**
 * Công cụ thử tải.  ./loadtest.sh [--levels 50,100,200,400] [--seconds 20] [--rate 1] [--out file.csv]
 *
 * Mỗi mức:
 *  1. Tạo thư mục dữ liệu TẠM với đủ nhân viên và khách giả (mỗi nhân viên nhận tối đa 3 khách), không đụng data/.
 *     Khách có sẵn token nên vào thẳng bằng "resume", khỏi phải đăng ký từng người.
 *  2. Chạy server ở một TIẾN TRÌNH JAVA RIÊNG (Main), cổng ngẫu nhiên.
 *  3. Mở N kết nối WebSocket: ceil(N/4) nhân viên + phần còn lại là khách -> mỗi khách có một cặp chat thật.
 *  4. Mỗi khách gửi `rate` tin/giây; nhân viên nhận tin nào trả lời ngay tin đó.
 *     Nội dung tin = "LT|<System.nanoTime() lúc gửi>|..."; phía NHẬN (bên kia cuộc chat) lấy nanoTime hiện tại
 *     trừ đi -> độ trễ đầu-cuối gửi -> server -> nhận. Client gửi và nhận cùng một JVM nên nanoTime so được.
 *  5. Sau thời gian đo, chờ thêm 3 giây để nhận nốt rồi tính: trung bình, p50, p95, p99, tin/giây, lỗi, mất tin.
 * Server vẫn bật chống spam (5 tin/giây mỗi người). Một nhân viên trả lời 3 khách nên --rate không được quá 1.6.
 * Lưu ý: client và server chạy CÙNG MÁY nên tranh CPU với nhau; độ trễ không gồm độ trễ mạng thật.
 */
public final class LoadTest {
    private static final String DEPARTMENT = "tu-van";
    private static final String PASSWORD = "lt-matkhau";
    private static final int DRAIN_MS = 3000;

    /** Kết quả một mức tải. */
    public static final class Result {
        public int connections, agents, customers, seconds;
        public double ratePerCustomer;
        public long sent, received, lost, errors;
        public double avgMs, p50Ms, p95Ms, p99Ms, msgPerSec;
        public long setupMs;
    }

    // ===================== CLIENT =====================

    /** Một kết nối WebSocket giả lập khách hoặc nhân viên. */
    static final class LtClient implements WebSocket.Listener {
        final boolean agent;
        final Level level;
        WebSocket ws;
        final CountDownLatch ready = new CountDownLatch(1); // login_ok (nv) / được phân công (khách)
        private final StringBuilder buf = new StringBuilder();
        private CompletableFuture<?> sendChain = CompletableFuture.completedFuture(null);

        LtClient(boolean agent, Level level) { this.agent = agent; this.level = level; }

        /**
         * WebSocket của java.net.http không cho gọi sendText khi lần gửi trước chưa xong,
         * nên mọi lần gửi được xâu chuỗi tuần tự (thenCompose) dưới khoá của client này.
         */
        void send(String json) {
            synchronized (this) {
                sendChain = sendChain.thenCompose(v -> ws.sendText(json, true)).exceptionally(e -> {
                    level.error("gửi thất bại: " + e);
                    return null;
                });
            }
        }

        @Override
        public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
            buf.append(data);
            if (last) {
                String text = buf.toString();
                buf.setLength(0);
                try {
                    handle(Json.parseObject(text));
                } catch (RuntimeException e) {
                    level.error("xử lý tin lỗi: " + e);
                }
            }
            w.request(1);
            return null;
        }

        private void handle(Map<String, Object> m) {
            String type = Json.str(m, "type");
            if (type == null) return;
            switch (type) {
                case "login_ok": ready.countDown(); break;
                case "signed_in": send(Json.stringify(Json.obj("type", "resume", "token", m.get("token")))); break;
                case "customer_ok": send(Json.stringify(Json.obj("type", "customer_join", "issue", "Đo tải", "department", DEPARTMENT))); break;
                case "login_error": level.error("đăng nhập lỗi: " + m.get("message")); break;
                case "resume_failed": level.error("token bị từ chối"); break;
                case "rate_limited": level.error("bị chặn vì gửi quá nhanh"); break;
                case "status": if ("active".equals(m.get("status"))) ready.countDown(); break;
                case "message": {
                    long now = System.nanoTime();
                    @SuppressWarnings("unchecked")
                    Map<String, Object> msg = (Map<String, Object>) m.get("message");
                    String from = Json.str(msg, "from"), text = Json.str(msg, "text");
                    boolean fromOther = agent ? "customer".equals(from) : "agent".equals(from);
                    if (!fromOther || text == null || !text.startsWith("LT|")) return;
                    long sentAt = Long.parseLong(text.substring(3, text.indexOf('|', 3)));
                    level.sample(now - sentAt);
                    // Nhân viên trả lời ngay -> đo cả chiều nhân viên -> khách
                    if (agent && level.replying) {
                        level.sent.incrementAndGet();
                        send(Json.stringify(Json.obj("type", "msg", "sessionId", m.get("sessionId"),
                                "text", "LT|" + System.nanoTime() + "|tra-loi")));
                    }
                    break;
                }
                case "error": level.error("server báo lỗi: " + m.get("message")); break;
                default: break;
            }
        }

        @Override
        public CompletionStage<?> onClose(WebSocket w, int code, String reason) {
            if (level.measuring) level.error("kết nối bị đóng " + code);
            return null;
        }

        @Override
        public void onError(WebSocket w, Throwable e) {
            if (level.measuring) level.error("lỗi kết nối: " + e);
        }
    }

    /** Trạng thái dùng chung của một mức tải (nhiều luồng callback cùng ghi -> Atomic / synchronized). */
    static final class Level {
        final AtomicLong sent = new AtomicLong(), errors = new AtomicLong();
        private final List<Long> samples = new ArrayList<>(100_000);
        volatile boolean measuring, replying;
        private final List<String> firstErrors = new ArrayList<>();

        synchronized void sample(long nanos) { samples.add(nanos); }

        synchronized long[] samples() {
            long[] a = new long[samples.size()];
            for (int i = 0; i < a.length; i++) a[i] = samples.get(i);
            return a;
        }

        void error(String msg) {
            errors.incrementAndGet();
            synchronized (firstErrors) { if (firstErrors.size() < 5) firstErrors.add(msg); }
        }
    }

    // ===================== CHẠY MỘT MỨC =====================

    public static Result runLevel(int total, int seconds, double ratePerCustomer, boolean verbose) throws Exception {
        int agents = (total + 3) / 4;
        int customers = total - agents;
        if (total + 5 >= 500) throw new IllegalArgumentException("Tổng kết nối phải dưới giới hạn 500 của server");

        Path dir = Files.createTempDirectory("loadtest");
        // Mọi tài khoản giả dùng chung một mật khẩu đã băm, khỏi phải băm hàng trăm lần
        String hash = PasswordUtil.hash(PASSWORD);
        List<Object> list = new ArrayList<>();
        for (int i = 1; i <= agents; i++)
            list.add(Json.obj("username", String.format("lt%03d", i), "name", "NV thử tải " + i, "password", hash, "role", "AGENT", "department", DEPARTMENT));

        List<Object> customerRows = new ArrayList<>();
        long expiresAt = System.currentTimeMillis() + Config.customerTokenMs;
        for (int i = 1; i <= customers; i++)
            customerRows.add(Json.obj("username", "khach" + i, "name", "Khách thử tải " + i, "password", hash,
                    "token", "lt-token-" + i, "tokenExpiresAt", expiresAt));
        String db = Json.stringify(Json.obj("agents", list, "customers", customerRows));
        Files.write(dir.resolve("db.json"), db.getBytes(StandardCharsets.UTF_8));

        int port;
        try (ServerSocket probe = new ServerSocket(0)) { port = probe.getLocalPort(); }
        String java = Paths.get(System.getProperty("java.home"), "bin", "java").toString();
        Process server = new ProcessBuilder(java, "-Dfile.encoding=UTF-8", "-cp", System.getProperty("java.class.path"),
                "Main", String.valueOf(port), "--data", dir.toString(), "--web", "web-dist")
                .redirectErrorStream(true).redirectOutput(dir.resolve("server.log").toFile()).start();
        Thread killer = new Thread(server::destroyForcibly);
        Runtime.getRuntime().addShutdownHook(killer);

        Level level = new Level();
        List<LtClient> all = new ArrayList<>();
        ExecutorService cbPool = Executors.newFixedThreadPool(8, r -> { Thread t = new Thread(r, "lt-callback"); t.setDaemon(true); return t; });
        ScheduledExecutorService ticker = Executors.newScheduledThreadPool(4, r -> { Thread t = new Thread(r, "lt-gui"); t.setDaemon(true); return t; });
        Result res = new Result();
        try {
            waitForPort(port, 20_000);
            HttpClient http = HttpClient.newBuilder().executor(cbPool).build();
            URI uri = URI.create("ws://localhost:" + port + "/ws");
            long t0 = System.currentTimeMillis();

            // 1) Nhân viên đăng nhập (theo lô 20 kết nối để không tràn backlog của ServerSocket)
            List<LtClient> agentClients = new ArrayList<>();
            for (int i = 0; i < agents; i++) agentClients.add(new LtClient(true, level));
            connectAll(http, uri, agentClients);
            for (int i = 0; i < agents; i++)
                agentClients.get(i).send(Json.stringify(Json.obj("type", "login", "username", String.format("lt%03d", i + 1), "password", PASSWORD)));
            awaitAll(agentClients, 60, "nhân viên đăng nhập");

            // 2) Khách vào hàng đợi và được phân công
            List<LtClient> customerClients = new ArrayList<>();
            for (int i = 0; i < customers; i++) customerClients.add(new LtClient(false, level));
            connectAll(http, uri, customerClients);
            for (int i = 0; i < customers; i++)
                customerClients.get(i).send(Json.stringify(Json.obj("type", "resume", "token", "lt-token-" + (i + 1))));
            awaitAll(customerClients, 60, "khách được phân công");
            all.addAll(agentClients);
            all.addAll(customerClients);
            res.setupMs = System.currentTimeMillis() - t0;
            if (level.errors.get() > 0 && verbose) System.out.println("   (lỗi trong lúc khởi tạo: " + level.errors.get() + ")");
            level.errors.set(0);

            // 3) Đo: mỗi khách gửi rate tin/giây, lệch pha ngẫu nhiên
            level.measuring = true;
            level.replying = true;
            long periodMs = Math.max(1, Math.round(1000 / ratePerCustomer));
            Random rnd = new Random(42);
            for (LtClient c : customerClients) {
                ticker.scheduleAtFixedRate(() -> {
                    level.sent.incrementAndGet();
                    c.send(Json.stringify(Json.obj("type", "msg", "text", "LT|" + System.nanoTime() + "|khach")));
                }, rnd.nextInt((int) periodMs), periodMs, TimeUnit.MILLISECONDS);
            }
            Thread.sleep(seconds * 1000L);
            ticker.shutdownNow();
            ticker.awaitTermination(2, TimeUnit.SECONDS);
            level.replying = false;   // ngừng tạo tin mới, chờ nhận nốt
            Thread.sleep(DRAIN_MS);
            level.measuring = false;

            long[] lat = level.samples();
            Arrays.sort(lat);
            res.connections = total;
            res.agents = agents;
            res.customers = customers;
            res.seconds = seconds;
            res.ratePerCustomer = ratePerCustomer;
            res.sent = level.sent.get();
            res.received = lat.length;
            res.lost = Math.max(0, res.sent - res.received);
            res.errors = level.errors.get();
            res.msgPerSec = lat.length / (double) seconds;
            if (lat.length > 0) {
                double sum = 0;
                for (long v : lat) sum += v;
                res.avgMs = sum / lat.length / 1e6;
                res.p50Ms = pct(lat, 0.50);
                res.p95Ms = pct(lat, 0.95);
                res.p99Ms = pct(lat, 0.99);
            }
            if (verbose && !level.firstErrors.isEmpty()) System.out.println("   Lỗi đầu tiên: " + level.firstErrors);
            return res;
        } finally {
            level.measuring = false;
            for (LtClient c : all) if (c.ws != null) c.ws.abort();
            server.destroy();                       // SIGTERM -> shutdown hook của server lưu file
            if (!server.waitFor(10, TimeUnit.SECONDS)) server.destroyForcibly();
            try { Runtime.getRuntime().removeShutdownHook(killer); } catch (IllegalStateException ignored) { }
            ticker.shutdownNow();
            cbPool.shutdownNow();
            deleteTree(dir);
        }
    }

    private static double pct(long[] sorted, double q) {
        int idx = (int) Math.ceil(q * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(sorted.length - 1, idx))] / 1e6;
    }

    private static void connectAll(HttpClient http, URI uri, List<LtClient> clients) throws Exception {
        for (int from = 0; from < clients.size(); from += 20) {
            List<CompletableFuture<WebSocket>> batch = new ArrayList<>();
            int to = Math.min(clients.size(), from + 20);
            for (int i = from; i < to; i++) batch.add(http.newWebSocketBuilder().buildAsync(uri, clients.get(i)));
            for (int i = from; i < to; i++) clients.get(i).ws = batch.get(i - from).get(20, TimeUnit.SECONDS);
        }
    }

    private static void awaitAll(List<LtClient> clients, int timeoutSec, String what) throws Exception {
        long end = System.currentTimeMillis() + timeoutSec * 1000L;
        int ok = 0;
        for (LtClient c : clients) {
            long left = end - System.currentTimeMillis();
            if (left > 0 && c.ready.await(left, TimeUnit.MILLISECONDS)) ok++;
        }
        if (ok < clients.size()) throw new IllegalStateException(what + ": chỉ " + ok + "/" + clients.size() + " thành công");
    }

    private static void waitForPort(int port, long timeoutMs) throws Exception {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            try (Socket s = new Socket("localhost", port)) { return; } catch (IOException e) { Thread.sleep(100); }
        }
        throw new IllegalStateException("Server không khởi động được trên cổng " + port);
    }

    private static void deleteTree(Path dir) {
        try (Stream<Path> w = Files.walk(dir)) {
            w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) { }
    }

    // ===================== THÔNG TIN MÁY =====================

    static String machineInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append("CPU: ").append(cpuModel()).append(" | ").append(Runtime.getRuntime().availableProcessors()).append(" luồng phần cứng\n");
        sb.append("RAM: ").append(totalRam()).append('\n');
        sb.append("Hệ điều hành: ").append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version"))
                .append(" (").append(System.getProperty("os.arch")).append(")\n");
        sb.append("Java: ").append(System.getProperty("java.vm.name")).append(' ').append(System.getProperty("java.version"))
                .append(" | heap tối đa client: ").append(Runtime.getRuntime().maxMemory() / 1024 / 1024).append(" MB\n");
        sb.append("Ghi chú: client và server chạy CÙNG MỘT MÁY (server ở tiến trình JVM riêng, kết nối qua localhost);\n")
          .append("         độ trễ đo được không gồm độ trễ mạng thật và hai bên tranh CPU với nhau.");
        return sb.toString();
    }

    private static String cpuModel() {
        try {
            for (String line : Files.readAllLines(Paths.get("/proc/cpuinfo")))
                if (line.startsWith("model name")) return line.substring(line.indexOf(':') + 1).trim();
        } catch (IOException ignored) { }
        String win = System.getenv("PROCESSOR_IDENTIFIER");
        return win != null ? win : "không rõ";
    }

    private static String totalRam() {
        try {
            for (String line : Files.readAllLines(Paths.get("/proc/meminfo")))
                if (line.startsWith("MemTotal")) {
                    long kb = Long.parseLong(line.replaceAll("\\D+", ""));
                    return String.format(Locale.ROOT, "%.1f GB", kb / 1024.0 / 1024.0);
                }
        } catch (IOException | NumberFormatException ignored) { }
        return "không rõ";
    }

    // ===================== MAIN =====================

    public static void main(String[] args) throws Exception {
        int[] levels = {50, 100, 200, 400};
        int seconds = 20;
        double rate = 1;
        String out = "loadtest_ketqua.csv";
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--levels": levels = Arrays.stream(args[++i].split(",")).mapToInt(Integer::parseInt).toArray(); break;
                case "--seconds": seconds = Integer.parseInt(args[++i]); break;
                case "--rate": rate = Double.parseDouble(args[++i]); break;
                case "--out": out = args[++i]; break;
                default:
                    System.out.println("Cách dùng: ./loadtest.sh [--levels 50,100,200,400] [--seconds 20] [--rate 1] [--out file.csv]");
                    return;
            }
        }
        double maxRate = Config.messagesPerSecond / Config.maxSessionsPerAgent;
        if (rate > maxRate) {
            System.out.printf(Locale.ROOT, "--rate tối đa %.1f, nhanh hơn thì server chặn nhân viên vì gửi quá nhanh.%n", maxRate);
            return;
        }
        Log.quiet = true;
        String info = machineInfo();
        System.out.println("=== THỬ TẢI HỆ THỐNG CHAT ===");
        System.out.println(info);
        System.out.println("Cấu hình: mỗi khách gửi " + rate + " tin/giây, nhân viên trả lời mỗi tin; đo " + seconds + " s mỗi mức.");
        System.out.println();

        List<Result> results = new ArrayList<>();
        for (int n : levels) {
            System.out.println("--> Mức " + n + " kết nối ...");
            try {
                Result r = runLevel(n, seconds, rate, true);
                results.add(r);
                System.out.printf(Locale.ROOT, "    xong: %d tin nhận, p95 = %.2f ms, lỗi = %d, mất = %d (khởi tạo %.1f s)%n",
                        r.received, r.p95Ms, r.errors, r.lost, r.setupMs / 1000.0);
            } catch (Exception e) {
                System.out.println("    THẤT BẠI: " + e.getMessage());
                Result r = new Result();
                r.connections = n;
                r.errors = -1;
                results.add(r);
            }
        }

        String header = "ket_noi,nhan_vien,khach,giay,tin_moi_khach_moi_giay,da_gui,da_nhan,mat,loi,tin_moi_giay,tb_ms,p50_ms,p95_ms,p99_ms";
        StringBuilder csv = new StringBuilder();
        csv.append("# Thử tải hệ thống chat - ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append('\n');
        for (String line : info.split("\n")) csv.append("# ").append(line).append('\n');
        csv.append(header).append('\n');
        for (Result r : results) {
            if (r.errors < 0) { csv.append(r.connections).append(",,,,,,,,THAT_BAI,,,,,\n"); continue; }
            csv.append(String.format(Locale.ROOT, "%d,%d,%d,%d,%.1f,%d,%d,%d,%d,%.1f,%.3f,%.3f,%.3f,%.3f%n",
                    r.connections, r.agents, r.customers, r.seconds, r.ratePerCustomer, r.sent, r.received, r.lost,
                    r.errors, r.msgPerSec, r.avgMs, r.p50Ms, r.p95Ms, r.p99Ms));
        }
        Files.write(Paths.get(out), csv.toString().getBytes(StandardCharsets.UTF_8));

        System.out.println();
        System.out.println("=== KẾT QUẢ (độ trễ gửi -> phía bên kia nhận) ===");
        System.out.printf("%-8s %-9s %-6s %-8s %-8s %-5s %-5s %-9s %-9s %-9s %-9s %-9s%n",
                "Kết nối", "NV/Khách", "Giây", "Đã gửi", "Đã nhận", "Mất", "Lỗi", "Tin/giây", "TB (ms)", "p50", "p95", "p99");
        for (Result r : results) {
            if (r.errors < 0) { System.out.printf("%-8d THẤT BẠI%n", r.connections); continue; }
            System.out.printf(Locale.ROOT, "%-8d %-9s %-6d %-8d %-8d %-5d %-5d %-9.1f %-9.2f %-9.2f %-9.2f %-9.2f%n",
                    r.connections, r.agents + "/" + r.customers, r.seconds, r.sent, r.received, r.lost, r.errors,
                    r.msgPerSec, r.avgMs, r.p50Ms, r.p95Ms, r.p99Ms);
        }
        System.out.println();
        System.out.println("Đã ghi CSV: " + Paths.get(out).toAbsolutePath());
    }
}
