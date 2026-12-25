package constants;

/** Lỗi báo cho người dùng. Service chỉ cần throw, Router sẽ bắt và gửi về client. */
public final class AppError extends RuntimeException {
    public AppError(String message) {
        super(message);
    }
}
