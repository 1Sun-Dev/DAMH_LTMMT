package chat.security;

import java.util.HashMap;
import java.util.Map;

/**
 * Giới hạn tốc độ gửi theo từng tài khoản/khách, kiểu "xô token": xô chứa tối đa messageBurst lượt,
 * mỗi tin tốn 1 lượt, mỗi giây được đổ thêm messagesPerSecond lượt. Hết lượt thì bị từ chối.
 * Có khoá riêng nhưng không gọi ra ngoài khi đang giữ khoá, nên không thể khoá chéo với ChatState.
 */
public final class RateLimiter {
    public enum Result { OK, REJECT, DISCONNECT }

    private static final class Bucket { double tokens; long updatedAt; int rejected; }

    private final double perSecond;
    private final int burst, maxRejected;
    private final Map<String, Bucket> buckets = new HashMap<>();

    public RateLimiter(SecurityConfig config) {
        perSecond = config.messagesPerSecond;
        burst = config.messageBurst;
        maxRejected = config.maxRejected;
    }

    public synchronized Result check(String key) {
        long now = System.nanoTime();
        if (buckets.size() > 1000) buckets.values().removeIf(b -> refilled(b, now) >= burst); // dọn người đã nghỉ
        Bucket b = buckets.get(key);
        if (b == null) {
            b = new Bucket();
            b.tokens = burst;
            buckets.put(key, b);
        } else {
            b.tokens = refilled(b, now);
        }
        b.updatedAt = now;
        if (b.tokens >= burst) b.rejected = 0; // đã nghỉ đủ lâu -> bỏ qua chuyện cũ
        if (b.tokens >= 1) {
            b.tokens--;
            return Result.OK;
        }
        return ++b.rejected > maxRejected ? Result.DISCONNECT : Result.REJECT;
    }

    private double refilled(Bucket b, long now) {
        return Math.min(burst, b.tokens + (now - b.updatedAt) / 1e9 * perSecond);
    }
}
