package express;

import entities.User;
import net.WebSocketConnection;
import utils.Json;
import java.util.Map;

/** Một yêu cầu từ client. Giống req bên Express. */
public final class Request {
    public final WebSocketConnection conn;
    /** Ai đang gửi. null = chưa đăng nhập, chưa tham gia. */
    public final User user;
    private final Map<String, Object> body;

    Request(WebSocketConnection conn, Map<String, Object> body) {
        this.conn = conn;
        this.user = conn.user;
        this.body = body;
    }

    /** Lấy một trường chữ. Thiếu hoặc sai kiểu thì trả về null. */
    public String text(String key) {
        return Json.str(body, key);
    }

    /** Lấy một trường số. Thiếu hoặc sai kiểu thì trả về 0. */
    public long number(String key) {
        return Json.num(body, key, 0);
    }

    /** Lấy một trường đúng/sai. Thiếu hoặc sai kiểu thì là false. */
    public boolean bool(String key) {
        return Json.bool(body, key);
    }
}
