package services;

import constants.AppError;
import constants.Errors;
import entities.Agent;
import entities.Department;
import entities.Role;
import entities.Session;
import models.AgentModel;
import models.DepartmentModel;
import models.SessionModel;

/** Chuyển khách cho một nhân viên khác, hoặc sang phòng ban khác. */
public final class TransferService {
    private TransferService() {}

    /** Nhân viên tự chuyển khách của mình. */
    public static void toAgent(Session session, String toUsername) {
        move(session, toUsername, "Đã chuyển cho ");
    }

    /** Quản lý giao lại: người đang giữ khách cần biết vì sao khách biến mất. */
    public static void toAgentByManager(Session session, String toUsername) {
        move(session, toUsername, "Quản lý đã giao cho ");
    }

    /**
     * Quản lý tiếp quản: nhận khách về mình, nhân viên cũ rời cuộc. Không đổi phòng ban của phiên
     * (quản lý không thuộc phòng nào) và không gọi khách mới cho quản lý, vì máy không tự giao khách cho quản lý.
     */
    public static void toManager(Session session, Agent manager) {
        Agent from = AgentModel.findByUsername(session.agent);
        from.sessionIds.remove(session.id);
        manager.sessionIds.add(session.id);
        session.agent = manager.username;
        session.agentSince = session.lastMessageId;
        SessionModel.save();

        NotifyService.sessionRemoved(from, session, "Quản lý " + manager.name + " đã tiếp quản cuộc chat");
        NotifyService.sessionStart(session, "Bạn đã tiếp quản từ " + from.name);
        ChatService.addSystemMessage(session, "Quản lý " + manager.name + " đã tiếp nhận cuộc chat của bạn");
        NotifyService.status(session);

        // Nhân viên cũ vừa trống một chỗ
        QueueService.assignWaiting();
    }

    private static void move(Session session, String toUsername, String textForSender) {
        Agent from = AgentModel.findByUsername(session.agent);
        Agent to = AgentModel.findByUsername(toUsername);
        checkReceiver(from, to);
        if (!to.department.equals(session.department)) {
            checkNotAlreadyIn(session, to.department);
        }

        from.sessionIds.remove(session.id);
        to.sessionIds.add(session.id);
        to.lastActiveAt = System.currentTimeMillis();
        session.agent = to.username;
        session.agentSince = session.lastMessageId;
        session.department = to.department;
        SessionModel.save();

        NotifyService.sessionRemoved(from, session, textForSender + to.name);
        NotifyService.sessionStart(session, "Được chuyển từ " + from.name);
        ChatService.addSystemMessage(session, "Bạn được chuyển từ " + from.name + " sang " + to.name);
        NotifyService.status(session);

        // Người chuyển vừa trống một chỗ
        QueueService.assignWaiting();
    }

    /** Khách chọn nhầm phòng: cho lên đầu hàng của phòng đúng. */
    public static void toDepartment(Session session, String departmentId) {
        Department department = DepartmentModel.findById(departmentId);
        checkDepartment(session, department);

        Agent from = AgentModel.findByUsername(session.agent);
        QueueService.returnToFront(session, department.id);

        NotifyService.sessionRemoved(from, session, "Đã chuyển sang phòng " + department.name);
        ChatService.addSystemMessage(session, "Bạn được chuyển sang phòng " + department.name + ".");
        QueueService.assignWaiting();
    }

    private static void checkReceiver(Agent from, Agent to) {
        if (to == null || to == from) {
            throw new AppError(Errors.RECEIVER_INVALID);
        }
        if (to.role != Role.AGENT) {
            throw new AppError(Errors.RECEIVER_INVALID);
        }
        if (!to.online || to.mustChangePassword) {
            throw new AppError(Errors.RECEIVER_OFFLINE);
        }
        if (to.paused) {
            throw new AppError(Errors.RECEIVER_PAUSED);
        }
        if (QueueService.isFull(to)) {
            throw new AppError(Errors.RECEIVER_FULL);
        }
    }

    private static void checkDepartment(Session session, Department department) {
        if (department == null || department.hidden) {
            throw new AppError(Errors.DEPARTMENT_INVALID);
        }
        if (department.id.equals(session.department)) {
            throw new AppError(Errors.SAME_DEPARTMENT);
        }
        if (!QueueService.hasAgentOnline(department.id)) {
            throw new AppError(Errors.DEPARTMENT_EMPTY);
        }
        checkNotAlreadyIn(session, department.id);
    }

    /** Khách mở được nhiều phòng, nhưng mỗi phòng một cuộc. Chuyển vào nữa là thành hai cuộc chung một phòng. */
    private static void checkNotAlreadyIn(Session session, String department) {
        // Phiên từ bản cũ không có tài khoản khách, nên không có cuộc nào khác
        if (session.customer == null) {
            return;
        }
        if (SessionModel.findOpenIn(session.customer, department) != null) {
            throw new AppError(Errors.ALREADY_IN_DEPARTMENT);
        }
    }
}
