package constants;

/** Lỗi báo cho người dùng. Service chỉ cần throw, Router sẽ bắt và gửi về client. */
public final class AppError extends RuntimeException {
    /** Mã trạng thái khi lỗi xảy ra trong một yêu cầu HTTP (tải file). Tin WebSocket không dùng tới. */
    public final int httpStatus;

    public AppError(String message) {
        this(message, HttpStatus.BAD_REQUEST);
    }

    public AppError(String message, int httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
    }
}
