package chat.handler;

import chat.net.WebSocketConnection;
import chat.security.AccessControl;
import chat.security.RateLimiter;
import chat.service.DisconnectService;
import chat.util.Json;
import chat.util.Log;
import java.util.HashMap;
import java.util.Map;

/**
 * Nhận tin JSON từ tầng mạng, nhìn trường "type" rồi gọi đúng service (giống router bên Express).
 * Bảng "type nào đi tới service nào" nằm trong ChatApp.
 */
public final class MessageRouter implements WebSocketConnection.Handler {
    /** Hàm xử lý một loại tin. */
    public interface Action { void run(WebSocketConnection c, Map<String, Object> m); }

    private final Map<String, Action> routes = new HashMap<>();
    private final AccessControl access;
    private final DisconnectService disconnect;
    private final RateLimiter limiter;

    public MessageRouter(AccessControl access, DisconnectService disconnect, RateLimiter limiter) {
        this.access = access;
        this.disconnect = disconnect;
        this.limiter = limiter;
    }

    /** Đăng ký hàm xử lý cho một type. Chỉ gọi khi khởi động, trước khi mở cổng. */
    public MessageRouter on(String type, Action action) {
        routes.put(type, action);
        return this;
    }

    @Override
    public void onOpen(WebSocketConnection c) {
        Log.info("WS#" + c.id + " MỞ kết nối từ " + c.remote);
    }

    @Override
    public void onText(WebSocketConnection c, String text) {
        if (tooFast(c)) return; // chặn trước khi đọc JSON để tốn ít công nhất
        Map<String, Object> m;
        try {
            m = Json.parseObject(text);
        } catch (Json.JsonException e) {
            Log.warn("WS#" + c.id + " JSON hỏng: " + e.getMessage());
            error(c, "JSON không hợp lệ");
            return;
        }
        String type = Json.str(m, "type");
        if (type == null) { error(c, "Thiếu trường type"); return; }
        if (type.equals("ping")) { c.send(Json.stringify(Json.obj("type", "pong"))); return; }
        Log.info("WS#" + c.id + " ← " + access.who(c) + " type=" + type);
        Action action = routes.get(type);
        if (action == null) { error(c, "Loại tin không hỗ trợ: " + type); return; }
        try {
            action.run(c, m);
        } catch (RuntimeException e) {
            Log.error("WS#" + c.id + " lỗi xử lý " + type + ": " + e);
            error(c, "Lỗi xử lý yêu cầu");
        }
    }

    /** Đếm theo tài khoản/khách nếu đã định danh, nên mở kết nối mới cũng không được thêm lượt. */
    private boolean tooFast(WebSocketConnection c) {
        String key = access.identified(c) ? access.who(c) : "WS#" + c.id;
        switch (limiter.check(key)) {
            case OK: return false;
            case DISCONNECT:
                Log.warn("WS#" + c.id + " " + key + " gửi dồn quá nhiều -> ngắt");
                c.close(1008, "Gửi quá nhanh");
                return true;
            default:
                c.send(Json.stringify(Json.obj("type", "rate_limited", "message", "Bạn gửi quá nhanh, vui lòng chậm lại")));
                return true;
        }
    }

    @Override
    public void onClose(WebSocketConnection c) { disconnect.disconnected(c); }

    private static void error(WebSocketConnection c, String msg) {
        c.send(Json.stringify(Json.obj("type", "error", "message", msg)));
    }
}
