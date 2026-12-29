package express;

import constants.AppError;
import constants.Errors;
import constants.HttpStatus;
import entities.User;
import net.HttpExchange;
import net.HttpHandler;
import utils.Json;
import utils.Log;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Router cho HTTP, giống app.post("/upload", auth, controller) bên Express.
 * Chỉ dùng cho tải file lên và xem file; mọi thứ khác vẫn đi qua WebSocket (Router).
 *
 * Khác Router của WebSocket: KHÔNG giữ Database.LOCK suốt yêu cầu, vì nhận một video 25 MB
 * có thể mất vài giây. Service tự khóa ở những đoạn ngắn đụng tới dữ liệu (giống router.onSlow).
 */
public final class HttpRouter implements HttpHandler {
    /** Lỗi xảy ra khi file còn nhỏ hơn mức này thì đọc bỏ phần còn lại, để trình duyệt nhận được câu báo lỗi. */
    private static final long DISCARD_LIMIT = 1024 * 1024;

    private static final class Route {
        String method;
        String path;
        /** Đường dẫn kết thúc bằng "/" thì khớp mọi thứ phía sau: "/files/" khớp "/files/abc". */
        boolean prefix;
        HttpMiddleware middleware;
        HttpController controller;
    }

    private final List<Route> routes = new ArrayList<>();

    /** router.on("POST", "/upload", TokenAuth::chatMember, MediaController::upload) */
    public void on(String method, String path, HttpMiddleware middleware, HttpController controller) {
        Route route = new Route();
        route.method = method;
        route.path = path;
        route.prefix = path.endsWith("/");
        route.middleware = middleware;
        route.controller = controller;
        routes.add(route);
    }

    @Override
    public boolean handle(HttpExchange exchange) throws IOException {
        String path = exchange.path();
        List<Route> samePath = findByPath(path);
        if (samePath.isEmpty()) {
            return false; // không phải của app: để WebServer trả file giao diện
        }
        Route route = findByMethod(samePath, exchange.method());
        try {
            if (route == null) {
                throw new AppError(Errors.METHOD_NOT_ALLOWED, HttpStatus.METHOD_NOT_ALLOWED);
            }
            User user = route.middleware.check(exchange);
            route.controller.handle(exchange, user);
        } catch (AppError e) {
            exchange.discardBody(DISCARD_LIMIT);
            exchange.sendJson(e.httpStatus, Json.obj("error", e.getMessage()));
        } catch (RuntimeException e) {
            Log.error("Lỗi khi xử lý " + exchange.method() + " " + path + ": " + e);
            exchange.discardBody(DISCARD_LIMIT);
            exchange.sendJson(HttpStatus.SERVER_ERROR, Json.obj("error", Errors.SERVER_ERROR));
        }
        return true;
    }

    private List<Route> findByPath(String path) {
        List<Route> found = new ArrayList<>();
        for (Route route : routes) {
            if (matches(route, path)) {
                found.add(route);
            }
        }
        return found;
    }

    private static boolean matches(Route route, String path) {
        if (route.prefix) {
            return path.startsWith(route.path);
        }
        return path.equals(route.path);
    }

    private static Route findByMethod(List<Route> candidates, String method) {
        for (Route route : candidates) {
            if (route.method.equals(method)) {
                return route;
            }
        }
        return null;
    }
}
