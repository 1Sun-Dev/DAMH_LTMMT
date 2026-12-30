package middlewares;

import constants.AppError;
import constants.Errors;
import constants.HttpStatus;
import entities.Agent;
import entities.Customer;
import entities.Role;
import entities.User;
import models.AgentModel;
import models.Database;
import net.HttpExchange;
import services.CustomerTokenService;

/**
 * Kiểm tra người gọi HTTP (tải file lên, xem file).
 * WebSocket biết ai đang gửi nhờ kết nối đã đăng nhập; HTTP thì mỗi yêu cầu là một kết nối mới,
 * nên trình duyệt phải gửi kèm token ở header "Authorization: Bearer <token>" (giống JWT bên Express).
 * Token không đặt trên URL, vì URL hay bị lưu lại trong lịch sử trình duyệt và log.
 * Vai trò lấy từ tài khoản lưu ở server, không tin bất cứ thứ gì trình duyệt tự khai.
 */
public final class TokenAuth {
    private static final String BEARER = "Bearer ";

    private TokenAuth() {}

    /** Ai đã đăng nhập cũng được: khách, nhân viên, quản lý. Quyền xem từng file do service kiểm tra. */
    public static User signedIn(HttpExchange exchange) {
        String token = readToken(exchange);
        User user = findUser(token);
        if (user == null) {
            throw new AppError(Errors.NOT_SIGNED_IN, HttpStatus.UNAUTHORIZED);
        }
        return user;
    }

    /** Hai bên của cuộc chat. Quản lý chỉ xem, không gửi thay (giống Auth.chatMember của WebSocket). */
    public static User chatMember(HttpExchange exchange) {
        User user = signedIn(exchange);
        if (user.role == Role.MANAGER) {
            throw new AppError(Errors.NO_PERMISSION, HttpStatus.FORBIDDEN);
        }
        return user;
    }

    private static String readToken(HttpExchange exchange) {
        String header = exchange.header("authorization");
        if (header == null || !header.startsWith(BEARER)) {
            return null;
        }
        return header.substring(BEARER.length()).trim();
    }

    /** Token của nhân viên/quản lý hoặc của khách. Sai, đã hủy, hết hạn, tài khoản bị khóa thì trả null. */
    private static User findUser(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        synchronized (Database.LOCK) {
            Agent agent = AgentModel.findByToken(token);
            if (agent != null && !agent.disabled && !agent.mustChangePassword) {
                return new User(agent.role, agent.username);
            }
            Customer customer = CustomerTokenService.find(token);
            if (customer != null) {
                return new User(Role.CUSTOMER, customer.username);
            }
            return null;
        }
    }
}
