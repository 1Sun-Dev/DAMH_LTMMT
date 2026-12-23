package express;

/** Hàm xử lý một yêu cầu: (req, res) => { ... } */
public interface Controller {
    void handle(Request req, Response res);
}
