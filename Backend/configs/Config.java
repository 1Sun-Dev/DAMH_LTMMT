package configs;

/** Các con số chỉnh được, gom một chỗ. */
public final class Config {
    private static final long SECOND = 1000;
    private static final long MINUTE = 60 * SECOND;
    private static final long HOUR = 60 * MINUTE;

    /** Máy tự giao cho mỗi nhân viên tối đa bao nhiêu khách. Nhân viên tự chọn khách đang chờ thì được vượt. */
    public static int maxSessionsPerAgent = 3;
    /** Nhân viên rớt mạng quá lâu thì khách của họ về lại hàng đợi. */
    public static long agentGraceMs = 30 * SECOND;
    /** Khách đang chờ mà mất kết nối quá lâu thì coi như đã bỏ đi. */
    public static long customerGraceMs = 3 * MINUTE;

    /** Cuộc chat không có tin mới lâu thế này thì tự đóng, để khách không giữ chỗ của nhân viên mãi. */
    public static long idleChatMs = 15 * MINUTE;

    /** Khách xem lại được bao nhiêu cuộc chat cũ gần nhất của mỗi phòng. */
    public static int maxHistorySessions = 10;

    /** Token của khách sống bao lâu kể từ lần hoạt động cuối. */
    public static long customerTokenMs = 24 * HOUR;
    /** Sai mật khẩu quá số lần này thì phải chờ. */
    public static int maxLoginFails = 5;
    public static long loginBlockMs = 5 * MINUTE;

    /** Tốc độ gửi tin đều đặn, và số tin được gửi dồn một lúc. */
    public static double messagesPerSecond = 5;
    public static int messageBurst = 20;
    /** Bị từ chối quá số này mà vẫn gửi thì ngắt kết nối. */
    public static int maxRejected = 50;

    /** Dung lượng tối đa mỗi file. Câu báo lỗi trong Errors ghi 5 MB, 25 MB: đổi số ở đây thì sửa luôn câu đó. */
    public static long maxImageBytes = 5 * 1024 * 1024;
    public static long maxVideoBytes = 25 * 1024 * 1024;
    /** Ảnh đại diện chỉ cần nhỏ. Câu báo lỗi AVATAR_TOO_LARGE ghi 2 MB. */
    public static long maxAvatarBytes = 2 * 1024 * 1024;
    /** Mỗi người gửi được bấy nhiêu file trong một phút, để không ai làm đầy ổ đĩa của server. */
    public static int uploadsPerMinute = 10;

    /** Bao lâu gửi PING một lần, để đo RTT và phát hiện kết nối đã chết. */
    public static long pingMs = 5 * SECOND;

    /** Dữ liệu đổi thì chờ bấy lâu rồi mới ghi db.json, để nhiều thay đổi gần nhau chỉ tốn một lần ghi. */
    public static long saveDelayMs = 300;

    private Config() {}
}
