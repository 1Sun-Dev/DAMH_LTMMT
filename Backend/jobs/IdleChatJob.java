package jobs;

import configs.Config;
import entities.EndReason;
import entities.Session;
import entities.SessionStatus;
import models.SessionModel;
import services.SessionService;

/** Cuộc chat im lặng quá lâu: tự đóng, trả chỗ cho khách khác. */
final class IdleChatJob {
    private IdleChatJob() {}

    static void run() {
        for (Session session : SessionModel.findAll()) {
            if (isIdle(session)) {
                SessionService.close(session, EndReason.IDLE, "hệ thống vì im lặng quá lâu");
            }
        }
    }

    /** Khách đang đứng chờ thì không tính, vì chưa có ai để nói chuyện. */
    private static boolean isIdle(Session session) {
        if (session.status != SessionStatus.ACTIVE) {
            return false;
        }
        long silentMs = System.currentTimeMillis() - session.lastMessageAt;
        return silentMs > Config.idleChatMs;
    }
}
