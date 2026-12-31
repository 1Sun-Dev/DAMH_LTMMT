package services;

import constants.AppError;
import constants.Errors;
import entities.Agent;
import entities.Customer;
import entities.EndReason;
import entities.Role;
import entities.Session;
import entities.SessionStatus;
import entities.User;
import models.AgentModel;
import models.CustomerModel;
import models.QueueModel;
import models.SessionModel;

/** Tìm phiên mà người dùng được phép đụng vào, và kết thúc phiên. */
public final class SessionService {
    private SessionService() {}

    /**
     * Khách: chỉ được phiên của chính họ. Không gửi sessionId thì là cuộc chat mở gần nhất.
     * Nhân viên: chỉ được phiên đang mở và do mình phụ trách.
     */
    public static Session findForUser(User user, String sessionId) {
        if (user.role == Role.CUSTOMER) {
            return findForCustomer(user.id, sessionId);
        }

        Session session = SessionModel.findById(sessionId);
        if (session == null) {
            throw new AppError(Errors.NOT_YOUR_SESSION);
        }
        if (session.status != SessionStatus.ACTIVE) {
            throw new AppError(Errors.NOT_YOUR_SESSION);
        }
        if (!user.id.equals(session.agent)) {
            throw new AppError(Errors.NOT_YOUR_SESSION);
        }
        return session;
    }

    /** Dành cho quản lý: phiên của nhân viên nào cũng được, miễn là đang diễn ra. */
    public static Session findActive(String sessionId) {
        Session session = SessionModel.findById(sessionId);
        if (session == null) {
            throw new AppError(Errors.CHAT_NOT_ACTIVE);
        }
        if (session.status != SessionStatus.ACTIVE) {
            throw new AppError(Errors.CHAT_NOT_ACTIVE);
        }
        return session;
    }

    /** Dành cho quản lý: phiên nào cũng được, đang diễn ra hay đã kết thúc. */
    public static Session findAny(String sessionId) {
        Session session = SessionModel.findById(sessionId);
        if (session == null) {
            throw new AppError(Errors.CHAT_NOT_FOUND);
        }
        return session;
    }

    /** Để đọc: nhân viên chỉ được phiên mình phụ trách, quản lý được mọi phiên đang diễn ra. */
    public static Session findForStaff(User user, String sessionId) {
        if (user.role == Role.MANAGER) {
            return findActive(sessionId);
        }
        return findForUser(user, sessionId);
    }

    /** sessionId do trình duyệt gửi lên nên không tin được, phải so lại chủ của phiên. */
    private static Session findForCustomer(String username, String sessionId) {
        if (sessionId == null) {
            return findCurrent(username);
        }
        Session session = SessionModel.findById(sessionId);
        if (session == null) {
            throw new AppError(Errors.NOT_YOUR_SESSION);
        }
        if (!username.equals(session.customer)) {
            throw new AppError(Errors.NOT_YOUR_SESSION);
        }
        return session;
    }

    /** Cuộc chat mở gần nhất của một khách. */
    private static Session findCurrent(String username) {
        Customer customer = CustomerModel.findByUsername(username);
        Session session = SessionModel.findById(customer.sessionId);
        if (session == null) {
            throw new AppError(Errors.NO_SESSION);
        }
        return session;
    }

    /** Khách hoặc nhân viên bấm kết thúc. */
    public static void end(User user, Session session) {
        if (session.status == SessionStatus.ENDED) {
            return;
        }
        String closedBy = nameOf(user, session);
        close(session, EndReason.ENDED, closedBy);
    }

    /** Mọi kiểu kết thúc đều đi qua đây. */
    public static void close(Session session, EndReason reason, String closedBy) {
        QueueModel.remove(session.department, session.id);
        session.status = SessionStatus.ENDED;
        session.endReason = reason;
        session.endedAt = System.currentTimeMillis();

        ChatService.addSystemMessage(session, endText(reason, closedBy));
        NotifyService.status(session);
        releaseAgent(session, closedBy);

        // Vừa trống một chỗ: gọi khách tiếp theo
        QueueService.assignWaiting();
    }

    private static void releaseAgent(Session session, String closedBy) {
        Agent agent = AgentModel.findByUsername(session.agent);
        if (agent == null) {
            return;
        }
        agent.sessionIds.remove(session.id);
        NotifyService.sessionEnded(agent, session, closedBy);
    }

    private static String nameOf(User user, Session session) {
        if (user.role == Role.CUSTOMER) {
            return session.customerName;
        }
        return AgentModel.findByUsername(user.id).name;
    }

    private static String endText(EndReason reason, String closedBy) {
        if (reason == EndReason.ABANDONED) {
            return "Bạn đã rời hàng đợi quá lâu nên phiên chat được đóng lại.";
        }
        if (reason == EndReason.NOTE) {
            return "Đã nhận lời nhắn của bạn. Nhân viên sẽ liên hệ lại.";
        }
        if (reason == EndReason.IDLE) {
            return "Phiên chat tự đóng vì đã lâu không có tin nhắn mới.";
        }
        return "Phiên chat đã kết thúc bởi " + closedBy + ".";
    }
}
