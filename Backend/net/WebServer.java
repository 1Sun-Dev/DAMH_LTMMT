package net;

import configs.Config;
import utils.Log;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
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
    private static final int MAX_CONNECTIONS = 500;
    private static final long DEAD_AFTER_MS = 30_000;

    private final int requestedPort;
    private final StaticFiles staticFiles;
    private final WebSocketConnection.Handler wsHandler;
    private final HttpHandler httpHandler;
    private final Set<WebSocketConnection> connections = ConcurrentHashMap.newKeySet();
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

    public WebServer(int port, Path webRoot, WebSocketConnection.Handler wsHandler, HttpHandler httpHandler) throws IOException {
        this.requestedPort = port;
        this.staticFiles = new StaticFiles(webRoot);
        this.wsHandler = wsHandler;
        this.httpHandler = httpHandler;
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
        }, Config.pingMs, Config.pingMs, TimeUnit.MILLISECONDS);
    }

    public int getPort() {
        return serverSocket.getLocalPort();
    }

    public void stop() {
        running = false;
        try {
            serverSocket.close();
        } catch (IOException ignored) {
            // đằng nào cũng đang đóng
        }
        heartbeat.shutdownNow();
        for (WebSocketConnection c : connections) {
            c.close(1001, "Server tắt");
        }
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
                    try {
                        handle(s);
                    } finally {
                        active.decrementAndGet();
                    }
                });
            } catch (IOException e) {
                if (running) {
                    Log.error("Lỗi accept: " + e.getMessage());
                }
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

            String head = HttpRequest.readHeader(in);
            if (head == null) {
                return;
            }
            HttpRequest req = HttpRequest.parse(head);
            if (req == null) {
                HttpResponse.text(out, 400, "Bad Request", "Yêu cầu không hợp lệ");
                return;
            }

            if (req.isWebSocketUpgrade()) {
                // Nếu bắt tay thành công, WebSocketConnection tự đóng socket (sau khi gửi close frame)
                upgraded = WebSocketHandshake.accept(req, out, remote);
                if (upgraded) {
                    runWebSocket(s, in, out);
                }
            } else {
                serveHttp(s, req, in, out, remote);
            }
        } catch (SocketException e) {
            // client đóng giữa chừng
        } catch (IOException e) {
            // mất mạng giữa chừng
        } finally {
            if (!upgraded) {
                closeQuietly(s);
            }
        }
    }

    /**
     * Yêu cầu HTTP thường: hỏi app trước (tải file lên /upload, xem file /files/...),
     * app không nhận thì mới trả file giao diện trong web-dist/.
     */
    private void serveHttp(Socket s, HttpRequest req, InputStream in, OutputStream out, String remote) throws IOException {
        String ip = s.getInetAddress().getHostAddress();
        HttpExchange exchange = new HttpExchange(req, in, out, ip);
        boolean handled = httpHandler.handle(exchange);
        if (!handled) {
            staticFiles.serve(out, req.method, req.target, remote);
        }
    }

    private void closeQuietly(Socket s) {
        try {
            s.close();
        } catch (IOException ignored) {
            // socket đã đóng rồi thì thôi
        }
    }

    /** Sau bắt tay, cùng socket TCP đó chuyển sang truyền frame WebSocket. */
    private void runWebSocket(Socket s, InputStream in, OutputStream out) throws IOException {
        try {
            s.setSoTimeout(0); // từ giờ đọc chặn vô thời hạn; việc phát hiện chết do heartbeat đảm nhiệm
        } catch (SocketException e) {
            s.close(); // client đã đóng ngay sau bắt tay
            throw e;
        }
        WebSocketConnection ws = new WebSocketConnection(s, in, out, wsHandler);
        Log.info("Có kết nối mới từ máy " + ws.ip);
        connections.add(ws);
        NetStats.opened(ws);
        try {
            ws.run(); // chặn trên luồng này tới khi kết nối đóng
        } finally {
            connections.remove(ws);
            NetStats.closed(ws);
        }
    }
}
