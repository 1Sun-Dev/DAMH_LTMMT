package net;

import utils.Log;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Phục vụ giao diện đã build trong thư mục web-dist/, chặn truy cập ra ngoài thư mục này. */
final class StaticFiles {
    /**
     * Trang chỉ được tải code từ chính server này. Ảnh, video trong chat được tải bằng fetch (kèm token)
     * rồi hiện qua địa chỉ blob: nằm trong bộ nhớ trình duyệt, nên phải cho phép blob: ở img-src và media-src.
     */
    private static final String CONTENT_SECURITY_POLICY =
            "default-src 'self'; connect-src 'self' ws: wss:; img-src 'self' blob:; media-src 'self' blob:";

    private final Path webRoot;

    StaticFiles(Path webRoot) throws IOException {
        this.webRoot = webRoot.toAbsolutePath().normalize().toRealPath();
    }

    void serve(OutputStream out, String method, String target, String remote) throws IOException {
        boolean head = "HEAD".equals(method);
        if (!"GET".equals(method) && !head) {
            HttpResponse.text(out, 405, "Method Not Allowed", "Chỉ hỗ trợ GET");
            return;
        }

        String path = target;
        int q = path.indexOf('?');
        if (q >= 0) {
            path = path.substring(0, q);
        }
        try {
            // giải mã %xx (giữ nguyên dấu '+', vì trong đường dẫn '+' không phải dấu cách)
            path = URLDecoder.decode(path.replace("+", "%2B"), "UTF-8");
        } catch (IllegalArgumentException e) {
            HttpResponse.text(out, 400, "Bad Request", "URL sai");
            return;
        }
        if (path.equals("/")) {
            path = "/index.html";
        }

        // CHỐNG PATH TRAVERSAL: chuẩn hoá đường dẫn rồi kiểm tra vẫn nằm trong thư mục giao diện
        // (chặn "/../data/db.json", "%2e%2e/", "\..\" và symlink trỏ ra ngoài)
        if (!path.startsWith("/") || path.indexOf('\0') >= 0 || path.contains("\\")) {
            HttpResponse.text(out, 400, "Bad Request", "Đường dẫn không hợp lệ");
            return;
        }
        Path file = webRoot.resolve(path.substring(1)).normalize();
        if (!file.startsWith(webRoot)) {
            Log.warn("Chặn path traversal từ " + remote + ": " + target);
            HttpResponse.text(out, 403, "Forbidden", "Cấm truy cập");
            return;
        }
        // /chat, /agent là trang của React Router, không phải file thật: trả index.html để React tự chọn màn
        if (isPagePath(path) && !Files.exists(file)) {
            file = webRoot.resolve("index.html");
        }
        if (!Files.isRegularFile(file) || !file.toRealPath().startsWith(webRoot)) {
            HttpResponse.text(out, 404, "Not Found", "Không tìm thấy " + path);
            return;
        }
        byte[] body = Files.readAllBytes(file);
        String header = "HTTP/1.1 200 OK\r\n"
                + "Content-Type: " + contentType(file.getFileName().toString()) + "\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Cache-Control: no-cache\r\n"
                + "X-Content-Type-Options: nosniff\r\n"
                + "Content-Security-Policy: " + CONTENT_SECURITY_POLICY + "\r\n"
                + "Connection: close\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.ISO_8859_1));
        if (!head) {
            out.write(body);
        }
        out.flush();
    }

    /** Đường dẫn trang thì phần cuối không có đuôi file: /chat là trang, /assets/a.js là file. */
    private static boolean isPagePath(String path) {
        String lastPart = path.substring(path.lastIndexOf('/') + 1);
        return !lastPart.contains(".");
    }

    private static String contentType(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.endsWith(".html")) {
            return "text/html; charset=utf-8";
        }
        if (n.endsWith(".css")) {
            return "text/css; charset=utf-8";
        }
        if (n.endsWith(".js")) {
            return "application/javascript; charset=utf-8";
        }
        if (n.endsWith(".json")) {
            return "application/json; charset=utf-8";
        }
        if (n.endsWith(".png")) {
            return "image/png";
        }
        if (n.endsWith(".svg")) {
            return "image/svg+xml";
        }
        if (n.endsWith(".ico")) {
            return "image/x-icon";
        }
        return "application/octet-stream";
    }
}
