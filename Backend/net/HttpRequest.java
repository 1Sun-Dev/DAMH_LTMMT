package net;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Đọc và phân tích phần đầu của một yêu cầu HTTP (dòng yêu cầu + header). */
final class HttpRequest {
    private static final int MAX_HEADER = 8192;

    final String method, target;
    /** Tên header viết thường -> giá trị. */
    final Map<String, String> headers;

    private HttpRequest(String method, String target, Map<String, String> headers) {
        this.method = method;
        this.target = target;
        this.headers = headers;
    }

    boolean isWebSocketUpgrade() { return "websocket".equalsIgnoreCase(headers.get("upgrade")); }

    /** Phân tích header thô; trả về null nếu dòng yêu cầu sai quy cách. */
    static HttpRequest parse(String head) {
        String[] lines = head.split("\r\n");
        String[] req = lines[0].split(" ");
        if (req.length != 3 || !req[2].startsWith("HTTP/1.")) {
            return null;
        }
        Map<String, String> headers = new HashMap<>();
        for (int k = 1; k < lines.length; k++) {
            int c = lines[k].indexOf(':');
            if (c > 0) {
                headers.put(lines[k].substring(0, c).trim().toLowerCase(Locale.ROOT), lines[k].substring(c + 1).trim());
            }
        }
        return new HttpRequest(req[0], req[1], headers);
    }

    /** Đọc phần header HTTP tới dòng trống \r\n\r\n, giới hạn 8 KB. */
    static String readHeader(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int state = 0; // đếm chuỗi \r\n\r\n
        while (true) {
            int b = in.read();
            if (b < 0) {
                return null;
            }
            buf.write(b);
            if (buf.size() > MAX_HEADER) {
                return null;
            }
            if ((state == 0 || state == 2) && b == '\r') {
                state++;
            }
            else if ((state == 1 || state == 3) && b == '\n') state++;
            else state = (b == '\r') ? 1 : 0;
            if (state == 4) {
                break;
            }
        }
        return buf.toString(StandardCharsets.ISO_8859_1.name()).trim();
    }
}
