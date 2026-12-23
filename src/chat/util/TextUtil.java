package chat.util;

/** Kiểm tra và rút gọn chuỗi do người dùng nhập. */
public final class TextUtil {
    private TextUtil() {}

    /** Bỏ khoảng trắng hai đầu; trả về null nếu rỗng hoặc dài quá max. */
    public static String clean(String s, int max) {
        if (s == null) return null;
        s = s.trim();
        return s.isEmpty() || s.length() > max ? null : s;
    }

    /** Cắt ngắn chuỗi trước khi ghi log. */
    public static String safe(String s) {
        if (s == null) return "null";
        return s.length() > 30 ? s.substring(0, 30) + "…" : s;
    }
}
