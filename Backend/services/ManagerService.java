package services;

import constants.AppError;
import constants.Errors;
import entities.Agent;
import entities.Role;
import entities.Session;
import entities.User;
import models.AgentModel;
import models.Database;
import models.DepartmentModel;
import net.WebSocketConnection;
import utils.PasswordUtil;

/** Quản lý thêm, khóa tài khoản nhân viên; xem và giao lại cuộc chat. */
public final class ManagerService {
    private static final int ACCOUNT_DISABLED = 4001;

    private ManagerService() {}

    /** Chỉ tạo được nhân viên, không tạo được quản lý khác. */
    public static void createAgent(String username, String name, String password, String department) {
        if (!DepartmentModel.exists(department)) {
            throw new AppError(Errors.DEPARTMENT_INVALID);
        }

        // Băm ở ngoài ổ khóa vì chậm
        String hash = PasswordUtil.hash(password);

        synchronized (Database.LOCK) {
            if (AuthService.isUsernameTaken(username)) {
                throw new AppError(Errors.USERNAME_TAKEN);
            }
            AgentModel.create(username, name, hash, Role.AGENT, department);
            AgentModel.save();
            NotifyService.agents();
        }
    }

    public static void setDisabled(String username, boolean disabled) {
        Agent agent = AgentModel.findByUsername(username);
        if (agent == null || agent.role != Role.AGENT) {
            throw new AppError(Errors.AGENT_INVALID);
        }

        agent.disabled = disabled;
        AgentModel.save();
        if (disabled) {
            kickOut(agent);
        }
        NotifyService.agents();
    }

    /** Mở xem một cuộc chat. Từ lúc này tin mới của cuộc đó cũng được gửi cho quản lý. */
    public static void watchChat(User user, String sessionId) {
        Session session = SessionService.findActive(sessionId);
        Agent manager = AgentModel.findByUsername(user.id);
        manager.watchingId = session.id;
        NotifyService.chatView(manager, session);
    }

    public static void unwatchChat(User user) {
        Agent manager = AgentModel.findByUsername(user.id);
        manager.watchingId = null;
    }

    /** Giao khách của bất kỳ nhân viên nào cho người khác. */
    public static void assignChat(String sessionId, String toUsername) {
        Session session = SessionService.findActive(sessionId);
        TransferService.toAgentByManager(session, toUsername);
    }

    private static void kickOut(Agent agent) {
        WebSocketConnection conn = agent.conn;
        ConnectionService.signOut(agent, "Nhân viên đã rời ca, bạn được ưu tiên đưa lên đầu hàng đợi.");
        if (conn == null) {
            return;
        }
        NotifyService.loggedOut(conn, Errors.ACCOUNT_DISABLED);
        conn.close(ACCOUNT_DISABLED, "Tài khoản bị khóa");
    }
}
