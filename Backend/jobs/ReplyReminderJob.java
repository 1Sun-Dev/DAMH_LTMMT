package jobs;

import entities.Session;
import models.SessionModel;
import services.ReminderService;

/** Mỗi giây xem cuộc chat nào khách đang chờ trả lời quá lâu. */
final class ReplyReminderJob {
    private ReplyReminderJob() {}

    static void run() {
        for (Session session : SessionModel.findAll()) {
            ReminderService.check(session);
        }
    }
}
