package services;

import configs.Config;
import constants.Errors;
import net.WebSocketConnection;
import utils.PasswordUtil;

/** Kiểm tra mật khẩu kèm chống dò. Dùng chung cho khách, nhân viên và quản lý. */
final class PasswordService {
    private static final int POLICY_VIOLATION = 1008;

    private PasswordService() {}

    /**
     * account là tên để đếm số lần sai. savedHash là null nếu tài khoản không tồn tại.
     * Băm mất vài chục ms nên phải gọi ở ngoài ổ khóa.
     */
    static boolean check(String account, String ip, String password, String savedHash) {
        boolean allowed = LoginLockService.tryAttempt(account, ip);
        if (!allowed) {
            return false;
        }
        if (savedHash == null) {
            // Vẫn băm một lần, để không ai đo thời gian mà đoán được tài khoản có tồn tại không
            PasswordUtil.hash(password);
            return false;
        }

        boolean correct = PasswordUtil.verify(password, savedHash);
        if (correct) {
            LoginLockService.clear(account, ip);
        }
        return correct;
    }

    /** Báo sai mật khẩu, sai nhiều quá thì ngắt kết nối. */
    static void reportWrong(WebSocketConnection conn, String account) {
        long waitMinutes = LoginLockService.waitMinutes(account, conn.ip);
        if (waitMinutes > 0) {
            NotifyService.loginError(conn, "Sai quá nhiều lần. Vui lòng thử lại sau " + waitMinutes + " phút.");
        } else {
            NotifyService.loginError(conn, Errors.LOGIN_WRONG);
        }

        conn.loginFails = conn.loginFails + 1;
        if (conn.loginFails >= Config.maxLoginFails) {
            conn.close(POLICY_VIOLATION, "Sai mật khẩu quá nhiều lần");
        }
    }
}
