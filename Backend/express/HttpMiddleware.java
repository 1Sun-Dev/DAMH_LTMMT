package express;

import entities.User;
import net.HttpExchange;

/** Chạy trước controller HTTP: tìm xem ai đang gọi. Không cho qua thì throw AppError. */
public interface HttpMiddleware {
    User check(HttpExchange exchange);
}
