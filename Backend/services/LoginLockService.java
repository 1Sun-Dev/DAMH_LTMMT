package services;

import configs.Config;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Chống dò mật khẩu: đếm số lần sai theo cặp tài khoản + IP.
 * Không đếm theo kết nối, nên ngắt ra nối lại cũng không được đếm lại từ đầu.
 */
public final class LoginLockService {
    private static final int MAX_ROWS = 10_000;
    private static final double MINUTE_MS = 60_000;

    private static final class Attempts {
        int count;
        long expiresAt;
    }

    /** Đầy thì tự xóa dòng cũ nhất, để kẻ xấu không gửi vô số tên làm đầy RAM. */
    private static final Map<String, Attempts> rows = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Attempts> eldest) {
            return size() > MAX_ROWS;
        }
    };

    private LoginLockService() {}

    /**
     * Gọi TRƯỚC khi kiểm tra mật khẩu. Lượt thử bị trừ ngay, nên thử song song nhiều kết nối
     * cũng không vượt được giới hạn. Trả về false nếu đang bị chặn.
     */
    public static synchronized boolean tryAttempt(String username, String ip) {
        long now = System.currentTimeMillis();
        String key = keyOf(username, ip);

        Attempts attempts = rows.get(key);
        if (attempts == null || now >= attempts.expiresAt) {
            attempts = new Attempts();
            rows.remove(key);
            rows.put(key, attempts);
        }
        if (attempts.count >= Config.maxLoginFails) {
            return false;
        }

        attempts.count = attempts.count + 1;
        attempts.expiresAt = now + Config.loginBlockMs;
        return true;
    }

    /** Đăng nhập đúng thì xóa bộ đếm. */
    public static synchronized void clear(String username, String ip) {
        rows.remove(keyOf(username, ip));
    }

    /** Quản lý vừa đặt lại mật khẩu: bỏ mọi lần sai trước đó, người quên mật khẩu thường đã thử sai nhiều lần. */
    public static synchronized void clearAccount(String username) {
        String ending = "|" + username;
        rows.keySet().removeIf(key -> key.endsWith(ending));
    }

    /** Còn phải chờ mấy phút. 0 = vẫn được thử. */
    public static synchronized long waitMinutes(String username, String ip) {
        Attempts attempts = rows.get(keyOf(username, ip));
        if (attempts == null || attempts.count < Config.maxLoginFails) {
            return 0;
        }

        long waitMs = attempts.expiresAt - System.currentTimeMillis();
        if (waitMs <= 0) {
            return 0;
        }
        return (long) Math.ceil(waitMs / MINUTE_MS);
    }

    public static synchronized void reset() {
        rows.clear();
    }

    private static String keyOf(String username, String ip) {
        String name = String.valueOf(username);
        if (name.length() > 50) {
            name = name.substring(0, 50);
        }
        return ip + "|" + name;
    }
}
