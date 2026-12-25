package services;

import constants.AppError;
import constants.Errors;
import entities.Role;
import entities.Session;
import entities.User;
import models.SessionModel;

/** Dấu "Đã xem": mỗi phía đã đọc tới tin số mấy. */
public final class SeenService {
    private SeenService() {}

    public static void markSeen(User user, Session session, long upTo) {
        if (upTo < 1 || upTo > session.lastMessageId) {
            throw new AppError(Errors.SEEN_INVALID);
        }

        if (user.role == Role.CUSTOMER) {
            seenByCustomer(session, upTo);
        } else {
            seenByAgent(session, upTo);
        }
    }

    /** Chỉ được tăng: gói tin tới trễ mang số cũ thì bỏ qua. */
    private static void seenByCustomer(Session session, long upTo) {
        if (upTo <= session.seenByCustomer) {
            return;
        }
        session.seenByCustomer = upTo;
        SessionModel.save();
        NotifyService.customerSeen(session);
    }

    private static void seenByAgent(Session session, long upTo) {
        if (upTo <= session.seenByAgent) {
            return;
        }
        session.seenByAgent = upTo;
        SessionModel.save();
        NotifyService.agentSeen(session);
    }
}
