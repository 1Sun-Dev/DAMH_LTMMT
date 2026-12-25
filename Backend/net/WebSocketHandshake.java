package net;

import utils.Log;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;

/** Bắt tay nâng cấp HTTP -> WebSocket (RFC 6455 mục 4). Trả về false nếu đã từ chối. */
final class WebSocketHandshake {
    private static final String WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"; // hằng số RFC 6455

    private WebSocketHandshake() {}

    /*
     * Client gửi:  GET /ws HTTP/1.1, Upgrade: websocket, Connection: Upgrade,
     *              Sec-WebSocket-Key: <16 byte ngẫu nhiên dạng base64>, Sec-WebSocket-Version: 13
     * Server trả:  HTTP/1.1 101 Switching Protocols
     *              Sec-WebSocket-Accept = base64( SHA-1( key + GUID ) )
     * Sau dòng trống, cùng socket TCP đó chuyển sang truyền frame WebSocket.
     */
    static boolean accept(HttpRequest req, OutputStream out, String remote) throws IOException {
        String method = req.method, target = req.target;
        Map<String, String> h = req.headers;
        String key = h.get("sec-websocket-key");
        String conn = h.getOrDefault("connection", "").toLowerCase(Locale.ROOT);
        if (!"GET".equals(method) || !target.equals("/ws") || key == null || !conn.contains("upgrade")) {
            Log.warn("Bắt tay WS bị từ chối từ " + remote + " (" + method + " " + target + ")");
            HttpResponse.text(out, 400, "Bad Request", "Bắt tay WebSocket không hợp lệ");
            return false;
        }
        if (!"13".equals(h.get("sec-websocket-version"))) {
            out.write(("HTTP/1.1 426 Upgrade Required\r\nSec-WebSocket-Version: 13\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
            return false;
        }
        try {
            if (Base64.getDecoder().decode(key).length != 16) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException e) {
            HttpResponse.text(out, 400, "Bad Request", "Sec-WebSocket-Key sai");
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
        return true;
    }
}
