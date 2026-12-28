package express;

import entities.User;
import net.HttpExchange;
import java.io.IOException;

/** Hàm xử lý một yêu cầu HTTP: (req, res) => { ... }, kèm người gọi mà middleware đã tìm ra. */
public interface HttpController {
    void handle(HttpExchange exchange, User user) throws IOException;
}
