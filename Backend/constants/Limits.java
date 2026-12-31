package constants;

/** Giới hạn độ dài những gì người dùng nhập. */
public final class Limits {
    public static final int NAME = 50;
    public static final int ISSUE = 300;
    public static final int MESSAGE = 2000;
    /** Mã phòng ban, mã phiên, mã tin nhắn. */
    public static final int ID = 64;
    public static final int RATING_COMMENT = 300;
    public static final int NOTE_CONTACT = 100;
    public static final int NOTE_TEXT = 1000;
    public static final int PASSWORD_MIN = 8;
    public static final int PASSWORD_MAX = 200;
    public static final int PHONE = 20;
    public static final int EMAIL = 100;

    /** Ô tìm kiếm khi tra cứu chat cũ. */
    public static final int SEARCH = 100;
    public static final int DEPARTMENT = 40;
    public static final int TEMPLATE_TITLE = 40;
    public static final int TEMPLATE_TEXT = 500;
    public static final int BLOCK_REASON = 200;
    public static final int ANNOUNCEMENT = 1000;
    public static final int FAQ_KEYWORDS = 200;
    public static final int FAQ_ANSWER = 1000;

    private Limits() {}
}
