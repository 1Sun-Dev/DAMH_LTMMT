package express;

import constants.AppError;
import constants.Errors;
import middlewares.RateLimiter;
import models.Database;
import net.WebSocketConnection;
import services.ConnectionService;
import utils.Json;
import utils.Log;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Nhận tin từ mạng, nhìn trường "type" rồi gọi đúng controller. Giống Router bên Express.
 * Bảng "type nào gọi controller nào" nằm trong thư mục routes/.
 */
public final class Router implements WebSocketConnection.Handler {
    private static final class Route {
        Middleware middleware;
        Controller controller;
        boolean locked;
    }

    /** type -> route */
    private final Map<String, Route> routes = new HashMap<>();

    /** router.on("rate", Auth::customer, RatingController::rate) */
    public void on(String type, Middleware middleware, Controller controller) {
        add(type, middleware, controller, true);
    }

    /**
     * Dành cho việc chậm như băm mật khẩu: không giữ ổ khóa chung, để người khác không phải chờ.
     * Service phía sau phải tự khóa lúc đụng tới dữ liệu.
     */
    public void onSlow(String type, Middleware middleware, Controller controller) {
        add(type, middleware, controller, false);
    }

    private void add(String type, Middleware middleware, Controller controller, boolean locked) {
        Route route = new Route();
        route.middleware = middleware;
        route.controller = controller;
        route.locked = locked;
        routes.put(type, route);
    }

    /** Tên mọi lệnh đã khai báo. Test dùng để chắc chắn lệnh nào cũng có phân quyền. */
    public Set<String> types() {
        return routes.keySet();
    }

    @Override
    public void onText(WebSocketConnection conn, String text) {
        Response res = new Response(conn);
        try {
            RateLimiter.check(conn);
            Map<String, Object> body = parse(text);
            handle(conn, body, res);
        } catch (RateLimiter.TooFast e) {
            res.send("rate_limited", "message", e.getMessage());
        } catch (AppError e) {
            res.error(e.getMessage());
        } catch (RuntimeException e) {
            Log.error("Lỗi khi xử lý: " + e);
            res.error(Errors.SERVER_ERROR);
        }
    }

    @Override
    public void onClose(WebSocketConnection conn) {
        synchronized (Database.LOCK) {
            ConnectionService.disconnected(conn);
        }
    }

    private Map<String, Object> parse(String text) {
        try {
            return Json.parseObject(text);
        } catch (Json.JsonException e) {
            throw new AppError(Errors.JSON_INVALID);
        }
    }

    private void handle(WebSocketConnection conn, Map<String, Object> body, Response res) {
        String type = Json.str(body, "type");
        if (type == null) {
            throw new AppError(Errors.TYPE_MISSING);
        }
        if (type.equals("ping")) {
            res.send("pong");
            return;
        }

        Route route = routes.get(type);
        if (route == null) {
            throw new AppError(Errors.TYPE_UNKNOWN);
        }
        run(route, conn, body, res);
    }

    private void run(Route route, WebSocketConnection conn, Map<String, Object> body, Response res) {
        if (!route.locked) {
            runNow(route, conn, body, res);
            return;
        }
        synchronized (Database.LOCK) {
            runNow(route, conn, body, res);
        }
    }

    private void runNow(Route route, WebSocketConnection conn, Map<String, Object> body, Response res) {
        Request req = new Request(conn, body);
        route.middleware.check(req);
        route.controller.handle(req, res);
    }
}
