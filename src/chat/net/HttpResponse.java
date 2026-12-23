package chat.net;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Ghi phản hồi HTTP ngắn dạng văn bản (chủ yếu để báo lỗi). */
final class HttpResponse {
    private HttpResponse() {}

    static void text(OutputStream out, int code, String status, String msg) throws IOException {
        byte[] body = msg.getBytes(StandardCharsets.UTF_8);
        out.write(("HTTP/1.1 " + code + " " + status + "\r\n"
                + "Content-Type: text/plain; charset=utf-8\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Connection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        out.write(body);
        out.flush();
    }
}
