package chat.security;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Chống dò mật khẩu: đếm số lần sai theo cặp (tài khoản + IP), không theo kết nối,
 * nên ngắt ra nối lại cũng không được đếm lại từ đầu.
 * Có khoá riêng nhưng không gọi ra ngoài khi đang giữ khoá, nên không thể khoá chéo với ChatState.
 */
public final class LoginGuard {
    private static final int MAX_ENTRIES = 10_000; // chặn kẻ xấu gửi vô số tên để làm đầy RAM

    private static final class Attempts { int count; long expiresAt; }

    private final int maxFails;
    private final long blockMs;
    private final Map<String, Attempts> entries = new LinkedHashMap<>() {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Attempts> eldest) { return size() > MAX_ENTRIES; }
    };

    public LoginGuard(SecurityConfig config) {
        maxFails = config.maxLoginFails;
        blockMs = config.loginBlockMs;
    }

    /**
     * Gọi TRƯỚC khi kiểm tra mật khẩu. Lượt thử bị trừ ngay, nên mở nhiều kết nối
     * để thử song song cũng không vượt được giới hạn. Trả về false nếu đang bị chặn.
     */
    public synchronized boolean tryAttempt(String user, String ip) {
        long now = System.currentTimeMillis();
        String key = key(user, ip);
        Attempts e = entries.get(key);
        if (e == null || now >= e.expiresAt) {
            entries.remove(key);
            e = new Attempts();
            entries.put(key, e);
        }
        if (e.count >= maxFails) return false; // không gia hạn thêm: hết giờ là được thử lại
        e.count++;
        e.expiresAt = now + blockMs;
        return true;
    }

    /** Đăng nhập đúng -> xoá bộ đếm. */
    public synchronized void success(String user, String ip) { entries.remove(key(user, ip)); }

    /** Số giây còn phải chờ; 0 nếu vẫn được thử. */
    public synchronized long waitSeconds(String user, String ip) {
        Attempts e = entries.get(key(user, ip));
        if (e == null || e.count < maxFails) return 0;
        return Math.max(0, (e.expiresAt - System.currentTimeMillis() + 999) / 1000);
    }

    private static String key(String user, String ip) {
        String u = String.valueOf(user);
        return ip + "|" + (u.length() > 50 ? u.substring(0, 50) : u);
    }
}
