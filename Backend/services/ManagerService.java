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

/** Quản lý thêm, sửa, khóa tài khoản nhân viên, đặt lại mật khẩu; xem và giao lại cuộc chat. */
public final class ManagerService {
    private static final int ACCOUNT_DISABLED = 4001;
    private static final String PASSWORD_RESET = "Quản lý vừa đặt lại mật khẩu của bạn. Hãy đăng nhập bằng mật khẩu mới.";

    private ManagerService() {}

    /** Chỉ tạo được nhân viên, không tạo được quản lý khác. */
    public static void createAgent(User user, String username, String name, String password, String department) {
        if (!DepartmentModel.isVisible(department)) {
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
            AuditService.write(user, "Thêm nhân viên " + name + " (" + username + ")");
            NotifyService.agents();
        }
    }

    /**
     * Đổi họ tên, chuyển phòng ban. Khách đang chat vẫn do người này tiếp cho xong,
     * từ giờ máy mới giao khách của phòng mới.
     */
    public static void updateAgent(User user, String username, String name, String department) {
        Agent agent = findAgent(username);
        boolean moved = !agent.department.equals(department);
        if (moved && !DepartmentModel.isVisible(department)) {
            throw new AppError(Errors.DEPARTMENT_INVALID);
        }
        agent.name = name;
        agent.department = department;
        AgentModel.save();
        writeUpdate(user, agent, moved);

        // Màn của chính người đó: tên mới, hàng đợi và lời nhắn của phòng mới
        User self = new User(agent.role, agent.username);
        NotifyService.profileSaved(agent.conn, ProfileService.view(self));
        NotifyService.notes(agent);
        ProfileService.tellOthers(self);
        QueueService.assignWaiting();
    }

    private static void writeUpdate(User user, Agent agent, boolean moved) {
        String text = "Sửa thông tin nhân viên " + agent.name + " (" + agent.username + ")";
        if (moved) {
            text = text + ", chuyển sang phòng " + DepartmentModel.findById(agent.department).name;
        }
        AuditService.write(user, text);
    }

    /** Đặt mật khẩu tạm. Người đang đăng nhập bằng mật khẩu cũ bị thoát ra ngay. */
    public static void resetPassword(User user, String username, String password) {
        synchronized (Database.LOCK) {
            findAgent(username);
        }
        // Băm ở ngoài ổ khóa vì chậm
        String hash = PasswordUtil.hash(password);

        synchronized (Database.LOCK) {
            Agent agent = findAgent(username);
            agent.passwordHash = hash;
            agent.mustChangePassword = true;
            AgentModel.save();
            LoginLockService.clearAccount(username);
            AuditService.write(user, "Đặt lại mật khẩu của " + agent.name + " (" + username + ")");
            kickOut(agent, PASSWORD_RESET);
            NotifyService.agents();
        }
    }

    public static void setDisabled(User user, String username, boolean disabled) {
        Agent agent = findAgent(username);
        agent.disabled = disabled;
        AgentModel.save();
        String action = disabled ? "Khóa tài khoản " : "Mở khóa tài khoản ";
        AuditService.write(user, action + agent.name + " (" + username + ")");
        if (disabled) {
            kickOut(agent, Errors.ACCOUNT_DISABLED);
        }
        NotifyService.agents();
    }

    /** Hạ xuống dưới số khách đang giữ thì không ai bị đuổi, chỉ là chưa nhận thêm cho tới khi vơi bớt. */
    public static void setMaxSessions(User user, String username, int max) {
        Agent agent = findAgent(username);
        agent.maxSessions = max;
        AgentModel.save();
        AuditService.write(user, "Đặt số khách tối đa của " + agent.name + " là " + max);
        // Vừa có thêm chỗ thì gọi khách đang chờ vào luôn; hàm này cũng báo mức mới cho mọi màn
        QueueService.assignWaiting();
    }

    private static Agent findAgent(String username) {
        Agent agent = AgentModel.findByUsername(username);
        if (agent == null || agent.role != Role.AGENT) {
            throw new AppError(Errors.AGENT_INVALID);
        }
        return agent;
    }

    /** Mở xem một cuộc chat. Từ lúc này tin mới của cuộc đó cũng được gửi cho quản lý. */
    public static void watchChat(User user, String sessionId) {
        Session session = SessionService.findActive(sessionId);
        Agent manager = AgentModel.findByUsername(user.id);
        manager.watchingId = session.id;
        AuditService.write(user, "Xem cuộc chat của khách " + session.customerName);
        NotifyService.chatView(manager, session);
    }

    public static void unwatchChat(User user) {
        Agent manager = AgentModel.findByUsername(user.id);
        manager.watchingId = null;
    }

    /** Giao khách của bất kỳ nhân viên nào cho người khác. */
    public static void assignChat(User user, String sessionId, String toUsername) {
        Session session = SessionService.findActive(sessionId);
        String fromName = AgentModel.findByUsername(session.agent).name;
        TransferService.toAgentByManager(session, toUsername);
        String toName = AgentModel.findByUsername(toUsername).name;
        AuditService.write(user, "Giao khách " + session.customerName + " từ " + fromName + " sang " + toName);
    }

    /** Nhắn riêng cho nhân viên đang phụ trách. Khách không thấy (xem ChatService.addInternalMessage). */
    public static void whisper(User user, String sessionId, String text, String cid) {
        Session session = SessionService.findActive(sessionId);
        Agent manager = AgentModel.findByUsername(user.id);
        ChatService.addInternalMessage(manager, session, text, cid);
    }

    public static void removeMessage(User user, String sessionId, long messageId) {
        Session session = SessionService.findAny(sessionId);
        MessageService.removeByManager(user, session, messageId);
    }

    /** Nhận khách về mình. Từ đó quản lý nhắn, gửi ảnh, kết thúc như một nhân viên, chỉ với cuộc này. */
    public static void takeOver(User user, String sessionId) {
        Session session = SessionService.findActive(sessionId);
        if (user.id.equals(session.agent)) {
            throw new AppError(Errors.ALREADY_TAKEN_OVER);
        }
        Agent manager = AgentModel.findByUsername(user.id);
        String fromName = AgentModel.findByUsername(session.agent).name;
        TransferService.toManager(session, manager);
        AuditService.write(user, "Tiếp quản cuộc chat của khách " + session.customerName + " từ " + fromName);
        // Gửi lại cuộc chat đang xem để màn quản lý biết cuộc này giờ là của mình và hiện ô nhập tin
        NotifyService.chatView(manager, session);
        NotifyService.activeChats();
    }

    private static void kickOut(Agent agent, String reason) {
        WebSocketConnection conn = agent.conn;
        ConnectionService.signOut(agent, "Nhân viên đã rời ca, bạn được ưu tiên đưa lên đầu hàng đợi.");
        if (conn == null) {
            return;
        }
        NotifyService.loggedOut(conn, reason);
        conn.close(ACCOUNT_DISABLED, "Đã bị đăng xuất");
    }
}
