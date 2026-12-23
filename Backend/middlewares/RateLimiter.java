package middlewares;

import configs.Config;
import constants.Errors;
import entities.User;
import net.WebSocketConnection;
import java.util.HashMap;
import java.util.Map;

/**
 * Chống gửi quá nhanh, giống express-rate-limit.
 * Mỗi người có một "ví" 20 lượt. Gửi một tin tốn 1 lượt, mỗi giây được nạp lại 5 lượt.
 */
public final class RateLimiter {
    private static final int POLICY_VIOLATION = 1008;
    private static final int CLEAN_UP_SIZE = 1000;

    /** Báo hết lượt. */
    public static final class TooFast extends RuntimeException {
        TooFast() {
            super(Errors.TOO_FAST);
        }
    }

    private static final class Wallet {
        double turns;
        long updatedAt;
        int rejected;
    }

    /** mã người gửi -> ví */
    private static final Map<String, Wallet> wallets = new HashMap<>();

    private RateLimiter() {}

    // synchronized trên hàm: mỗi lúc chỉ một luồng được chạy trong class này
    public static synchronized void check(WebSocketConnection conn) {
        Wallet wallet = findWallet(keyOf(conn));
        refill(wallet);

        if (wallet.turns >= 1) {
            wallet.turns = wallet.turns - 1;
            return;
        }

        wallet.rejected = wallet.rejected + 1;
        if (wallet.rejected > Config.maxRejected) {
            conn.close(POLICY_VIOLATION, "Gửi quá nhanh");
        }
        throw new TooFast();
    }

    public static synchronized void reset() {
        wallets.clear();
    }

    /** Đếm theo người chứ không theo kết nối, nên mở kết nối mới cũng không được thêm lượt. */
    private static String keyOf(WebSocketConnection conn) {
        User user = conn.user;
        if (user == null) {
            return "conn:" + conn.id;
        }
        return user.role + ":" + user.id;
    }

    private static Wallet findWallet(String key) {
        if (wallets.size() > CLEAN_UP_SIZE) {
            removeIdle();
        }
        if (!wallets.containsKey(key)) {
            wallets.put(key, newWallet());
        }
        return wallets.get(key);
    }

    private static Wallet newWallet() {
        Wallet wallet = new Wallet();
        wallet.turns = Config.messageBurst;
        wallet.updatedAt = System.currentTimeMillis();
        return wallet;
    }

    private static void refill(Wallet wallet) {
        long now = System.currentTimeMillis();
        wallet.turns = turnsAt(wallet, now);
        wallet.updatedAt = now;

        // Đã nghỉ đủ lâu thì bỏ qua chuyện cũ
        if (wallet.turns >= Config.messageBurst) {
            wallet.rejected = 0;
        }
    }

    private static double turnsAt(Wallet wallet, long now) {
        double seconds = (now - wallet.updatedAt) / 1000.0;
        double turns = wallet.turns + seconds * Config.messagesPerSecond;
        return Math.min(turns, Config.messageBurst);
    }

    /** Ví đã đầy lại nghĩa là lâu rồi không gửi, xóa đi cho nhẹ RAM. */
    private static void removeIdle() {
        long now = System.currentTimeMillis();
        wallets.values().removeIf(wallet -> turnsAt(wallet, now) >= Config.messageBurst);
    }
}
