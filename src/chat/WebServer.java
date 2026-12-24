package chat;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Server TCP tự viết: một cổng duy nhất phục vụ cả HTTP (file tĩnh) lẫn WebSocket (/ws).
 * Mỗi kết nối TCP được xử lý trên một luồng riêng lấy từ thread pool.
 */
public final class WebServer {
    private static final String WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"; // hằng số RFC 6455
    private static final int MAX_HEADER = 8192;
    private static final int MAX_CONNECTIONS = 500;
    private static final long DEAD_AFTER_MS = 30_000;

    private final int requestedPort;
    private final Path webRoot;
    private final WebSocketConnection.Handler wsHandler;
    private final NetStats stats = new NetStats();
    private final Set<WebSocketConnection> connections = stats.connections;
    private final long pingIntervalMs;
    private final AtomicInteger active = new AtomicInteger();
    private final AtomicInteger threadNo = new AtomicInteger();
    private final ExecutorService pool = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "conn-" + threadNo.incrementAndGet());
        t.setDaemon(true);
        return t;
    });
    private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "heartbeat");
        t.setDaemon(true);
        return t;
    });
    private ServerSocket serverSocket;
    private volatile boolean running;

    public WebServer(int port, Path webRoot, WebSocketConnection.Handler wsHandler, long pingIntervalMs) throws IOException {
        this.pingIntervalMs = pingIntervalMs;
        this.requestedPort = port;
        this.webRoot = webRoot.toAbsolutePath().normalize().toRealPath();
        this.wsHandler = wsHandler;
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket();
        serverSocket.setReuseAddress(true);
        // Lắng nghe trên 0.0.0.0 = mọi card mạng -> máy khác trong LAN truy cập được
        serverSocket.bind(new InetSocketAddress("0.0.0.0", requestedPort), 100);
        running = true;

        Thread acceptor = new Thread(this::acceptLoop, "accept");
        acceptor.setDaemon(false);
        acceptor.start();

        // Định kỳ gửi PING cho mọi kết nối; nếu quá DEAD_AFTER_MS không nhận được gì (kể cả PONG)
        // thì coi như mất kết nối (rút dây mạng, tắt Wi-Fi...) và đóng socket.
        heartbeat.scheduleAtFixedRate(() -> {
            long now = System.currentTimeMillis();
            for (WebSocketConnection c : connections) {
                if (now - c.lastSeen > DEAD_AFTER_MS) {
                    Log.warn("WS#" + c.id + " không phản hồi ping " + (now - c.lastSeen) / 1000 + "s -> ngắt");
                    c.abort();
                } else {
                    c.ping();
                }
            }
        }, pingIntervalMs, pingIntervalMs, TimeUnit.MILLISECONDS);
    }

    public int getPort() { return serverSocket.getLocalPort(); }

    public NetStats stats() { return stats; }

    public void stop() {
        running = false;
        try { serverSocket.close(); } catch (IOException ignored) {}
        heartbeat.shutdownNow();
        for (WebSocketConnection c : connections) c.close(1001, "Server tắt");
        pool.shutdown();
    }

    /** Vòng lặp accept: chặn chờ kết nối mới, mỗi kết nối giao cho một luồng trong pool. */
    private void acceptLoop() {
        Log.info("Đang lắng nghe trên 0.0.0.0:" + getPort());
        while (running) {
            try {
                Socket s = serverSocket.accept(); // chặn tới khi có client kết nối TCP
                if (active.incrementAndGet() > MAX_CONNECTIONS) {
                    active.decrementAndGet();
                    Log.warn("Quá nhiều kết nối, từ chối " + s.getRemoteSocketAddress());
                    s.close();
                    continue;
                }
                pool.execute(() -> {
                    try { handle(s); } finally { active.decrementAndGet(); }
                });
            } catch (IOException e) {
                if (running) Log.error("Lỗi accept: " + e.getMessage());
            }
        }
    }

    // ===================== XỬ LÝ 1 KẾT NỐI =====================

    private void handle(Socket s) {
        String remote = String.valueOf(s.getRemoteSocketAddress());
        boolean upgraded = false;
        try {
            s.setTcpNoDelay(true);
            s.setSoTimeout(10_000); // chống client mở kết nối rồi không gửi header
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = new BufferedOutputStream(s.getOutputStream());

            String head = readHeader(in);
            if (head == null) return;
            String[] lines = head.split("\r\n");
            String[] req = lines[0].split(" ");
            if (req.length != 3 || !req[2].startsWith("HTTP/1.")) {
                simple(out, 400, "Bad Request", "Yêu cầu không hợp lệ");
                return;
            }
            Map<String, String> headers = new HashMap<>();
            for (int k = 1; k < lines.length; k++) {
                int c = lines[k].indexOf(':');
                if (c > 0) headers.put(lines[k].substring(0, c).trim().toLowerCase(Locale.ROOT), lines[k].substring(c + 1).trim());
            }
            String method = req[0], target = req[1];

            if ("websocket".equalsIgnoreCase(headers.get("upgrade"))) {
                // Nếu bắt tay thành công, WebSocketConnection tự đóng socket (sau khi gửi close frame)
                upgraded = handshake(s, in, out, method, target, headers, remote);
            } else {
                serveStatic(out, method, target, remote);
            }
        } catch (SocketException e) {
            // client đóng giữa chừng
        } catch (IOException e) {
            Log.info("Kết nối " + remote + " lỗi: " + e.getMessage());
        } finally {
            if (!upgraded) try { s.close(); } catch (IOException ignored) {}
        }
    }

    /** Đọc phần header HTTP tới dòng trống \r\n\r\n, giới hạn 8 KB. */
    private String readHeader(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int state = 0; // đếm chuỗi \r\n\r\n
        while (true) {
            int b = in.read();
            if (b < 0) return null;
            buf.write(b);
            if (buf.size() > MAX_HEADER) return null;
            if ((state == 0 || state == 2) && b == '\r') state++;
            else if ((state == 1 || state == 3) && b == '\n') state++;
            else state = (b == '\r') ? 1 : 0;
            if (state == 4) break;
        }
        return buf.toString(StandardCharsets.ISO_8859_1.name()).trim();
    }

    // ===================== BẮT TAY WEBSOCKET =====================
    /*
     * Client gửi:  GET /ws HTTP/1.1, Upgrade: websocket, Connection: Upgrade,
     *              Sec-WebSocket-Key: <16 byte ngẫu nhiên dạng base64>, Sec-WebSocket-Version: 13
     * Server trả:  HTTP/1.1 101 Switching Protocols
     *              Sec-WebSocket-Accept = base64( SHA-1( key + GUID ) )
     * Sau dòng trống, cùng socket TCP đó chuyển sang truyền frame WebSocket.
     */
    private boolean handshake(Socket s, InputStream in, OutputStream out, String method, String target,
                              Map<String, String> h, String remote) throws IOException {
        String key = h.get("sec-websocket-key");
        String conn = h.getOrDefault("connection", "").toLowerCase(Locale.ROOT);
        if (!"GET".equals(method) || !target.equals("/ws") || key == null || !conn.contains("upgrade")) {
            Log.warn("Bắt tay WS bị từ chối từ " + remote + " (" + method + " " + target + ")");
            simple(out, 400, "Bad Request", "Bắt tay WebSocket không hợp lệ");
            return false;
        }
        if (!"13".equals(h.get("sec-websocket-version"))) {
            out.write(("HTTP/1.1 426 Upgrade Required\r\nSec-WebSocket-Version: 13\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
            return false;
        }
        try {
            if (Base64.getDecoder().decode(key).length != 16) throw new IllegalArgumentException();
        } catch (IllegalArgumentException e) {
            simple(out, 400, "Bad Request", "Sec-WebSocket-Key sai");
            return false;
        }
        String accept;
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            accept = Base64.getEncoder().encodeToString(sha1.digest((key + WS_GUID).getBytes(StandardCharsets.ISO_8859_1)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        out.write(("HTTP/1.1 101 Switching Protocols\r\n"
                + "Upgrade: websocket\r\n"
                + "Connection: Upgrade\r\n"
                + "Sec-WebSocket-Accept: " + accept + "\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        out.flush();
        s.setSoTimeout(0); // từ giờ đọc chặn vô thời hạn; việc phát hiện chết do heartbeat đảm nhiệm

        WebSocketConnection ws = new WebSocketConnection(s, in, out, wsHandler, stats);
        Log.info("WS#" + ws.id + " BẮT TAY thành công với " + remote);
        connections.add(ws);
        try {
            ws.run(); // chặn trên luồng này tới khi kết nối đóng
        } finally {
            connections.remove(ws);
        }
        return true;
    }

    // ===================== FILE TĨNH =====================

    private void serveStatic(OutputStream out, String method, String target, String remote) throws IOException {
        boolean head = "HEAD".equals(method);
        if (!"GET".equals(method) && !head) { simple(out, 405, "Method Not Allowed", "Chỉ hỗ trợ GET"); return; }

        String path = target;
        int q = path.indexOf('?');
        if (q >= 0) path = path.substring(0, q);
        try {
            // giải mã %xx (giữ nguyên dấu '+', vì trong đường dẫn '+' không phải dấu cách)
            path = URLDecoder.decode(path.replace("+", "%2B"), "UTF-8");
        } catch (IllegalArgumentException e) {
            simple(out, 400, "Bad Request", "URL sai");
            return;
        }
        if (path.equals("/")) path = "/index.html";

        // CHỐNG PATH TRAVERSAL: chuẩn hoá đường dẫn rồi kiểm tra vẫn nằm trong thư mục web/
        // (chặn "/../data/agents.json", "%2e%2e/", "\..\" và symlink trỏ ra ngoài)
        if (!path.startsWith("/") || path.indexOf('\0') >= 0 || path.contains("\\")) {
            simple(out, 400, "Bad Request", "Đường dẫn không hợp lệ");
            return;
        }
        Path file = webRoot.resolve(path.substring(1)).normalize();
        if (!file.startsWith(webRoot)) {
            Log.warn("Chặn path traversal từ " + remote + ": " + target);
            simple(out, 403, "Forbidden", "Cấm truy cập");
            return;
        }
        if (!Files.isRegularFile(file) || !file.toRealPath().startsWith(webRoot)) {
            simple(out, 404, "Not Found", "Không tìm thấy " + path);
            return;
        }
        byte[] body = Files.readAllBytes(file);
        String header = "HTTP/1.1 200 OK\r\n"
                + "Content-Type: " + contentType(file.getFileName().toString()) + "\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Cache-Control: no-cache\r\n"
                + "X-Content-Type-Options: nosniff\r\n"
                + "Content-Security-Policy: default-src 'self'; connect-src 'self' ws: wss:\r\n"
                + "Connection: close\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.ISO_8859_1));
        if (!head) out.write(body);
        out.flush();
        Log.info("HTTP " + method + " " + path + " -> 200 (" + body.length + " byte) " + remote);
    }

    private static void simple(OutputStream out, int code, String status, String msg) throws IOException {
        byte[] body = msg.getBytes(StandardCharsets.UTF_8);
        out.write(("HTTP/1.1 " + code + " " + status + "\r\n"
                + "Content-Type: text/plain; charset=utf-8\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Connection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        out.write(body);
        out.flush();
    }

    private static String contentType(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (n.endsWith(".json")) return "application/json; charset=utf-8";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".svg")) return "image/svg+xml";
        if (n.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }
}
