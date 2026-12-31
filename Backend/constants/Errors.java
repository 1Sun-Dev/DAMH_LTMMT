package constants;

/** Mọi câu báo lỗi, gom một chỗ. */
public final class Errors {
    public static final String JSON_INVALID = "JSON không hợp lệ";
    public static final String TYPE_MISSING = "Thiếu trường type";
    public static final String TYPE_UNKNOWN = "Loại tin không hỗ trợ";
    public static final String SERVER_ERROR = "Lỗi xử lý yêu cầu";
    public static final String TOO_FAST = "Bạn gửi quá nhanh, vui lòng chậm lại";

    public static final String NOT_SIGNED_IN = "Bạn chưa đăng nhập";
    public static final String ALREADY_SIGNED_IN = "Bạn đã đăng nhập rồi";
    public static final String NO_PERMISSION = "Không có quyền thực hiện lệnh này";
    public static final String NOT_YOUR_SESSION = "Không có quyền với phiên này";
    public static final String CHAT_NOT_ACTIVE = "Cuộc chat này không còn diễn ra";
    public static final String CHAT_NOT_FOUND = "Không tìm thấy cuộc chat này";
    public static final String ALREADY_TAKEN_OVER = "Bạn đang phụ trách cuộc chat này rồi";

    public static final String ANNOUNCEMENT_INVALID = "Vui lòng nhập nội dung thông báo (≤1000 ký tự)";
    public static final String ANNOUNCEMENT_TARGET_INVALID = "Chọn gửi cho tất cả, một phòng ban hoặc một nhân viên";
    public static final String ANNOUNCEMENT_NO_ONE = "Không có nhân viên nào nhận thông báo này";
    public static final String ANNOUNCEMENT_NOT_FOUND = "Không tìm thấy thông báo này";
    public static final String NOT_YOUR_NOTE = "Không có quyền với lời nhắn này";

    public static final String LOGIN_WRONG = "Sai tên đăng nhập hoặc mật khẩu";
    public static final String ACCOUNT_DISABLED = "Tài khoản đã bị khóa. Hãy liên hệ quản lý.";
    public static final String SIGNED_IN_ELSEWHERE = "Tài khoản đã đăng nhập ở nơi khác";

    public static final String ISSUE_INVALID = "Vui lòng nhập vấn đề cần hỗ trợ (≤300 ký tự)";
    public static final String SESSION_OPEN = "Bạn có cuộc chat chưa kết thúc ở phòng này";
    public static final String NO_SESSION = "Bạn chưa vào cuộc chat nào";
    public static final String DEPARTMENT_INVALID = "Phòng ban không hợp lệ";

    public static final String MESSAGE_EMPTY = "Tin nhắn trống";
    public static final String MESSAGE_TOO_LONG = "Tin nhắn quá dài (tối đa 2000 ký tự)";
    public static final String SEEN_INVALID = "Mã tin đã xem không hợp lệ";
    public static final String MESSAGE_NOT_FOUND = "Tin nhắn này không còn hoặc đã được thu hồi";
    public static final String NOT_YOUR_MESSAGE = "Chỉ thu hồi được tin của chính bạn";
    public static final String CANNOT_RECALL_ISSUE = "Không thu hồi được câu mở đầu cuộc chat";
    public static final String REACTION_INVALID = "Cảm xúc không hợp lệ";
    public static final String SESSION_ENDED = "Phiên đã kết thúc";

    public static final String FILE_TYPE_INVALID = "Chỉ gửi được ảnh JPG, PNG, GIF, WEBP hoặc video MP4, WEBM";
    public static final String FILE_CONTENT_MISMATCH = "Nội dung file không đúng là ảnh/video như đuôi file khai báo";
    public static final String IMAGE_TOO_LARGE = "Ảnh quá lớn (tối đa 5 MB)";
    public static final String VIDEO_TOO_LARGE = "Video quá lớn (tối đa 25 MB)";
    public static final String FILE_EMPTY = "File trống";
    public static final String FILE_SIZE_MISSING = "Thiếu dung lượng file (Content-Length)";
    public static final String FILE_INCOMPLETE = "File gửi lên bị thiếu, hãy gửi lại";
    public static final String FILE_NOT_FOUND = "Không tìm thấy file, hoặc bạn không có quyền xem";
    public static final String UPLOAD_TOO_FAST = "Bạn gửi file quá nhanh, vui lòng chờ một chút";
    public static final String NOT_FOUND = "Không tìm thấy";

    public static final String AVATAR_IMAGE_ONLY = "Ảnh đại diện phải là ảnh JPG, PNG, GIF hoặc WEBP";
    public static final String AVATAR_TOO_LARGE = "Ảnh đại diện quá lớn (tối đa 2 MB)";
    public static final String PHONE_INVALID = "Số điện thoại gồm 8-20 chữ số, được có dấu +, cách, chấm, gạch ngang";
    public static final String EMAIL_INVALID = "Email không hợp lệ (ví dụ ten@gmail.com, tối đa 100 ký tự)";
    public static final String OLD_PASSWORD_WRONG = "Mật khẩu hiện tại không đúng (sai nhiều lần thì phải chờ 5 phút)";
    public static final String PASSWORD_SAME = "Mật khẩu mới phải khác mật khẩu hiện tại";
    public static final String METHOD_NOT_ALLOWED = "Phương thức không được hỗ trợ";

    public static final String NOT_IN_QUEUE = "Khách này không còn trong hàng đợi";
    public static final String CUSTOMER_OFFLINE = "Khách này đang mất kết nối";
    public static final String YOU_ARE_PAUSED = "Bạn đang tạm nghỉ, hãy bấm Nhận khách lại trước";

    public static final String RECEIVER_INVALID = "Nhân viên nhận không hợp lệ";
    public static final String RECEIVER_OFFLINE = "Nhân viên này đang offline";
    public static final String RECEIVER_PAUSED = "Nhân viên này đang tạm nghỉ";
    public static final String RECEIVER_FULL = "Nhân viên này đã đủ khách";
    public static final String SAME_DEPARTMENT = "Khách đang ở phòng ban này rồi";
    public static final String ALREADY_IN_DEPARTMENT = "Khách đang có cuộc chat khác ở phòng ban đó";
    public static final String DEPARTMENT_EMPTY = "Phòng ban này chưa có ai trực";

    public static final String NOT_WAITING = "Chỉ để lại lời nhắn khi đang chờ";
    public static final String NOTE_INVALID = "Vui lòng nhập cách liên hệ (≤100 ký tự) và lời nhắn (≤1000 ký tự)";

    public static final String CANNOT_RATE = "Chỉ đánh giá được sau khi phiên với nhân viên đã kết thúc";
    public static final String ALREADY_RATED = "Bạn đã đánh giá phiên này";
    public static final String STARS_INVALID = "Số sao phải từ 1 đến 5";

    public static final String USERNAME_INVALID = "Tên đăng nhập gồm 3-30 ký tự a-z, 0-9, dấu _ hoặc dấu chấm";
    public static final String NAME_INVALID = "Vui lòng nhập họ tên (≤50 ký tự)";
    public static final String PASSWORD_INVALID = "Mật khẩu phải từ 8 đến 200 ký tự";
    public static final String USERNAME_TAKEN = "Tên đăng nhập đã tồn tại";
    public static final String MAX_SESSIONS_INVALID = "Số khách tối đa phải từ 1 đến 20";
    public static final String AGENT_INVALID = "Không tìm thấy nhân viên này";

    public static final String MUST_CHANGE_PASSWORD = "Hãy đổi mật khẩu trước khi làm việc tiếp";

    public static final String DATE_INVALID = "Ngày không hợp lệ";
    public static final String RANGE_INVALID = "Khoảng ngày không hợp lệ (tối đa 92 ngày)";
    public static final String RECORD_NOT_FOUND = "Không tìm thấy cuộc chat đã kết thúc này";

    public static final String DEPARTMENT_NAME_INVALID = "Vui lòng nhập tên phòng (≤40 ký tự)";
    public static final String DEPARTMENT_TAKEN = "Đã có phòng ban tên này";
    public static final String LAST_DEPARTMENT = "Phải còn ít nhất một phòng đang hiện cho khách";
    public static final String DAYS_INVALID = "Hãy chọn ít nhất một ngày làm việc";
    public static final String TIME_INVALID = "Giờ không hợp lệ (ví dụ 08:00)";
    public static final String HOURS_INVALID = "Giờ mở cửa phải trước giờ đóng cửa";
    public static final String TEMPLATE_INVALID = "Vui lòng nhập tên câu mẫu (≤40 ký tự) và nội dung (≤500 ký tự)";
    public static final String TEMPLATE_NOT_FOUND = "Câu mẫu này không còn";
    public static final String TOO_MANY_TEMPLATES = "Đã đủ 50 câu mẫu, hãy xóa bớt";
    public static final String FAQ_KEYWORDS_INVALID = "Vui lòng nhập từ khóa, cách nhau bằng dấu phẩy (≤200 ký tự)";
    public static final String FAQ_ANSWER_INVALID = "Vui lòng nhập câu trả lời (≤1000 ký tự)";
    public static final String FAQ_NOT_FOUND = "Câu hỏi này không còn";
    public static final String RECALL_TOO_LATE = "Chỉ thu hồi được tin trong vòng 24 giờ sau khi gửi";
    public static final String TOO_MANY_FAQS = "Đã đủ 50 câu hỏi thường gặp, hãy xóa bớt";
    public static final String CUSTOMER_INVALID = "Không tìm thấy tài khoản khách này";
    public static final String BLOCK_REASON_INVALID = "Vui lòng nhập lý do chặn (≤200 ký tự)";
    public static final String CUSTOMER_BLOCKED = "Tài khoản của bạn đã bị chặn. Hãy liên hệ với chúng tôi qua cách khác.";

    private Errors() {}
}
