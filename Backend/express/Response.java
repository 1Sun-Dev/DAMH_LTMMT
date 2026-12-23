package express;

import net.WebSocketConnection;
import utils.Json;
import java.util.Map;

/** Trả lời người vừa gửi yêu cầu. Giống res bên Express. */
public final class Response {
    private final WebSocketConnection conn;

    Response(WebSocketConnection conn) {
        this.conn = conn;
    }

    /** res.send("left") hoặc res.send("rated", "stars", 5) -> {type: "rated", stars: 5} */
    public void send(String type, Object... fields) {
        Map<String, Object> event = Json.obj("type", type);
        event.putAll(Json.obj(fields));
        conn.send(Json.stringify(event));
    }

    public void error(String message) {
        send("error", "message", message);
    }
}
