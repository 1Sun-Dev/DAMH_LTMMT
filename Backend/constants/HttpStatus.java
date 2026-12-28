package constants;

/** Mã trạng thái HTTP dùng khi tải file lên và tải file về. Là số cố định của giao thức, không phải số chỉnh được. */
public final class HttpStatus {
    public static final int OK = 200;
    public static final int BAD_REQUEST = 400;
    /** Chưa đăng nhập, hoặc token sai/hết hạn. */
    public static final int UNAUTHORIZED = 401;
    /** Đã đăng nhập nhưng vai trò không được làm việc này. */
    public static final int FORBIDDEN = 403;
    public static final int NOT_FOUND = 404;
    public static final int METHOD_NOT_ALLOWED = 405;
    /** Thiếu header Content-Length nên không biết trước file nặng bao nhiêu. */
    public static final int LENGTH_REQUIRED = 411;
    public static final int TOO_LARGE = 413;
    public static final int UNSUPPORTED_TYPE = 415;
    public static final int TOO_MANY_REQUESTS = 429;
    public static final int SERVER_ERROR = 500;

    private HttpStatus() {}

    /** Chữ đi kèm mã trong dòng đầu của phản hồi, ví dụ "HTTP/1.1 404 Not Found". */
    public static String reason(int status) {
        switch (status) {
            case OK: return "OK";
            case BAD_REQUEST: return "Bad Request";
            case UNAUTHORIZED: return "Unauthorized";
            case FORBIDDEN: return "Forbidden";
            case NOT_FOUND: return "Not Found";
            case METHOD_NOT_ALLOWED: return "Method Not Allowed";
            case LENGTH_REQUIRED: return "Length Required";
            case TOO_LARGE: return "Payload Too Large";
            case UNSUPPORTED_TYPE: return "Unsupported Media Type";
            case TOO_MANY_REQUESTS: return "Too Many Requests";
            default: return "Internal Server Error";
        }
    }
}
