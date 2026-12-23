package express;

/** Chạy trước controller. Không cho qua thì throw AppError. */
public interface Middleware {
    void check(Request req);
}
