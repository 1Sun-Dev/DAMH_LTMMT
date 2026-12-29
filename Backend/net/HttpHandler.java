package net;

import java.io.IOException;

/**
 * Phần app xử lý các yêu cầu HTTP ngoài file giao diện (tải file lên, xem file).
 * Tầng mạng không biết gì về nghiệp vụ, chỉ hỏi: "yêu cầu này của anh phải không?".
 */
public interface HttpHandler {
    /** Trả về false nếu không phải đường dẫn của app, để WebServer trả file giao diện như cũ. */
    boolean handle(HttpExchange exchange) throws IOException;
}
