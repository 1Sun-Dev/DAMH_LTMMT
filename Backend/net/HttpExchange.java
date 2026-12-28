package net;

import constants.HttpStatus;
import utils.Json;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/**
 * Một yêu cầu HTTP không phải file giao diện, ví dụ tải ảnh lên (POST /upload) hay xem ảnh (GET /files/...).
 * Gộp cả req lẫn res như bên Express: đọc dòng yêu cầu, header, phần thân; rồi trả lời đúng một lần.
 */
public final class HttpExchange {
    /** Mỗi lần đọc/ghi 64 KB: đủ lớn để chạy nhanh, đủ nhỏ để không giữ cả file video trong RAM. */
    private static final int CHUNK = 64 * 1024;

    private final HttpRequest request;
    private final InputStream in;
    private final OutputStream out;
    /** IP của máy gửi yêu cầu, chỉ để ghi log. */
    public final String ip;
    /** Số byte phần thân còn chưa đọc. Client có thể gửi dư, nhưng server không bao giờ đọc quá Content-Length. */
    private long bodyLeft;

    HttpExchange(HttpRequest request, InputStream in, OutputStream out, String ip) {
        this.request = request;
        this.in = in;
        this.out = out;
        this.ip = ip;
        this.bodyLeft = Math.max(0, contentLength());
    }

    public String method() {
        return request.method;
    }

    /** Đường dẫn, bỏ phần ?query: "/upload?session=ab" -> "/upload". */
    public String path() {
        String target = request.target;
        int question = target.indexOf('?');
        if (question < 0) {
            return target;
        }
        return target.substring(0, question);
    }

    /** Một tham số trên URL: "/upload?session=ab" thì query("session") là "ab". Không có thì null. */
    public String query(String name) {
        String target = request.target;
        int question = target.indexOf('?');
        if (question < 0) {
            return null;
        }
        String[] pairs = target.substring(question + 1).split("&");
        for (String pair : pairs) {
            int equals = pair.indexOf('=');
            if (equals < 0) {
                continue;
            }
            String key = pair.substring(0, equals);
            if (key.equals(name)) {
                return decode(pair.substring(equals + 1));
            }
        }
        return null;
    }

    /** Header theo tên, không phân biệt hoa thường. Không có thì null. */
    public String header(String name) {
        return request.headers.get(name.toLowerCase(Locale.ROOT));
    }

    /** Dung lượng phần thân client khai báo. -1 nếu thiếu hoặc không phải số. */
    public long contentLength() {
        String value = header("content-length");
        if (value == null) {
            return -1;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Phần thân (nội dung file). Chỉ cho đọc đúng Content-Length byte:
     * TCP là một dòng byte liền nhau, không có ranh giới, nên phải dựa vào con số này để biết file hết ở đâu.
     */
    public InputStream body() {
        return new InputStream() {
            @Override
            public int read() throws IOException {
                byte[] one = new byte[1];
                int count = read(one, 0, 1);
                if (count < 0) {
                    return -1;
                }
                return one[0] & 0xFF;
            }

            @Override
            public int read(byte[] buffer, int offset, int length) throws IOException {
                if (bodyLeft <= 0) {
                    return -1;
                }
                int allowed = (int) Math.min(length, bodyLeft);
                int count = in.read(buffer, offset, allowed);
                if (count > 0) {
                    bodyLeft = bodyLeft - count;
                }
                return count;
            }
        };
    }

    /**
     * Đọc bỏ phần thân chưa dùng, tối đa max byte.
     * Server từ chối file sớm (sai loại, quá lớn) trong khi trình duyệt vẫn đang gửi. Nếu đóng kết nối ngay,
     * trình duyệt thường chỉ thấy "mất kết nối" chứ không đọc được câu báo lỗi. Đọc bỏ phần còn lại cho
     * trình duyệt gửi xong rồi mới trả lời; file quá to thì thôi, đóng luôn để khỏi tốn băng thông.
     */
    public void discardBody(long max) {
        if (bodyLeft > max) {
            return;
        }
        byte[] buffer = new byte[CHUNK];
        try {
            InputStream body = body();
            while (body.read(buffer) > 0) {
                // chỉ đọc để bỏ đi
            }
        } catch (IOException e) {
            // client đã ngắt thì thôi
        }
    }

    /** Trả lời dạng JSON, ví dụ {"error": "Ảnh quá lớn"}. */
    public void sendJson(int status, Map<String, Object> body) throws IOException {
        byte[] bytes = Json.stringify(body).getBytes(StandardCharsets.UTF_8);
        String head = "HTTP/1.1 " + status + " " + HttpStatus.reason(status) + "\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + bytes.length + "\r\n"
                + "Cache-Control: no-store\r\n"
                + "X-Content-Type-Options: nosniff\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.ISO_8859_1));
        out.write(bytes);
        out.flush();
    }

    /**
     * Gửi một file ảnh/video về trình duyệt, đọc từng khúc 64 KB để video 25 MB không phải nằm hết trong RAM.
     * Content-Type lấy theo nội dung đã kiểm tra lúc tải lên, không theo tên file.
     * nosniff + CSP "default-src 'none'; sandbox": dù ai đó cố gửi file HTML đội lốt ảnh,
     * trình duyệt cũng không chạy được script nào trong đó.
     */
    public void sendFile(Path file, String mime, long size) throws IOException {
        String head = "HTTP/1.1 200 OK\r\n"
                + "Content-Type: " + mime + "\r\n"
                + "Content-Length: " + size + "\r\n"
                + "Content-Disposition: inline\r\n"
                + "Cache-Control: private, max-age=3600\r\n"
                + "X-Content-Type-Options: nosniff\r\n"
                + "Content-Security-Policy: default-src 'none'; sandbox\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.ISO_8859_1));
        byte[] buffer = new byte[CHUNK];
        try (InputStream fileIn = Files.newInputStream(file)) {
            int count = fileIn.read(buffer);
            while (count > 0) {
                out.write(buffer, 0, count);
                count = fileIn.read(buffer);
            }
        }
        out.flush();
    }

    private static String decode(String text) {
        try {
            return URLDecoder.decode(text, "UTF-8");
        } catch (UnsupportedEncodingException | IllegalArgumentException e) {
            return null;
        }
    }
}
