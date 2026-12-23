package jobs;

import configs.Config;
import entities.Department;
import entities.EndReason;
import entities.Session;
import models.DepartmentModel;
import models.QueueModel;
import models.SessionModel;
import services.SessionService;

/** Khách đang chờ mà bỏ đi quá lâu: đóng phiên, nhường chỗ cho người sau. */
final class CustomerTimeoutJob {
    private CustomerTimeoutJob() {}

    static void run() {
        for (Department department : DepartmentModel.findAll()) {
            for (String sessionId : QueueModel.findByDepartment(department.id)) {
                Session session = SessionModel.findById(sessionId);
                if (isGone(session)) {
                    SessionService.close(session, EndReason.ABANDONED, session.customerName);
                }
            }
        }
    }

    private static boolean isGone(Session session) {
        if (session.customerConn != null) {
            return false;
        }
        long awayMs = System.currentTimeMillis() - session.customerLeftAt;
        return awayMs > Config.customerGraceMs;
    }
}
