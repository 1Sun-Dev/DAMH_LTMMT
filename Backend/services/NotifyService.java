package services;

import entities.Agent;
import entities.Customer;
import entities.Department;
import entities.Role;
import entities.Session;
import entities.SessionStatus;
import models.AgentModel;
import models.FaqModel;
import models.DepartmentModel;
import models.QueueModel;
import models.SessionModel;
import models.SettingModel;
import models.TemplateModel;
import net.WebSocketConnection;
import utils.Json;
import java.util.List;
import java.util.Map;

/** Server chủ động gửi tin xuống client. Giống socket.emit(...) bên Socket.IO. */
public final class NotifyService {
    private NotifyService() {}

    // ----- Gửi cho khách -----

    /**
     * Đăng nhập xong. hasSession = true thì ngay sau đó có các tin "state", mỗi tin chở một cuộc chat.
     * openSessions giúp trình duyệt bỏ những cuộc đã bị đóng trong lúc mất mạng.
     */
    public static void customerOk(Customer customer, boolean hasSession, List<Session> open) {
        emit(customer.conn, "customer_ok",
            "token", customer.token,
            "username", customer.username,
            "name", customer.name,
            "phone", customer.phone,
            "email", customer.email,
            "avatar", customer.avatar,
            "hasSession", hasSession,
            "openSessions", ViewService.openSessions(open)
        );
    }

    public static void joined(Session session) {
        Map<String, Object> view = ViewService.sessionForCustomer(session);
        emit(session.customerConn, "joined", "session", view);
    }

    public static void sessionState(Session session) {
        Map<String, Object> view = ViewService.sessionForCustomer(session);
        emit(session.customerConn, "state", "session", view);
    }

    public static void status(Session session) {
        Map<String, Object> view = ViewService.status(session);
        view.put("sessionId", session.id);
        emitObject(session.customerConn, "status", view);
    }

    public static void agentTyping(Session session, boolean typing) {
        emit(session.customerConn, "typing", "sessionId", session.id, "typing", typing);
    }

    /** Nhân viên đã đọc: khách thấy chữ "Đã xem". */
    public static void agentSeen(Session session) {
        emit(session.customerConn, "seen", "sessionId", session.id, "upTo", session.seenByAgent);
    }

    /** Báo cho các khách của nhân viên này biết nhân viên đang online hay không. */
    public static void agentPresence(Agent agent) {
        for (String sessionId : agent.sessionIds) {
            Session session = SessionModel.findById(sessionId);
            emit(session.customerConn, "presence", "sessionId", session.id, "online", agent.online);
        }
    }

    // ----- Gửi cho nhân viên phụ trách -----

    public static void sessionStart(Session session, String note) {
        Map<String, Object> view = ViewService.sessionForAgent(session);
        emit(agentConn(session), "session_start", "session", view, "note", note);
    }

    public static void customerTyping(Session session, boolean typing) {
        emit(agentConn(session), "typing", "sessionId", session.id, "typing", typing);
    }

    /** Khách đã đọc: nhân viên thấy chữ "Đã xem". */
    public static void customerSeen(Session session) {
        emit(agentConn(session), "seen", "sessionId", session.id, "upTo", session.seenByCustomer);
    }

    public static void customerPresence(Session session) {
        boolean online = session.customerConn != null;
        emit(agentConn(session), "presence", "sessionId", session.id, "online", online);
    }

    public static void sessionRemoved(Agent agent, Session session, String reason) {
        emit(agent.conn, "session_removed", "sessionId", session.id, "reason", reason);
    }

    public static void sessionEnded(Agent agent, Session session, String closedBy) {
        emit(agent.conn, "session_ended", "sessionId", session.id, "by", closedBy);
    }

    // ----- Gửi cho cả hai phía -----

    public static void message(Session session, Map<String, Object> message) {
        toEveryone(session, "message", "sessionId", session.id, "message", message);
    }

    /** Tin cũ vừa đổi (có cảm xúc, bị thu hồi): gửi cả tin mới để thay tin cũ cùng mã. */
    public static void messageChanged(Session session, Map<String, Object> message) {
        toEveryone(session, "message_changed", "sessionId", session.id, "message", message);
    }

    public static void pinned(Session session) {
        toEveryone(session, "pinned", "sessionId", session.id, "messageId", session.pinnedId);
    }

    /** Khách, nhân viên phụ trách, và quản lý nào đang mở xem cuộc chat này. */
    private static void toEveryone(Session session, String type, Object... fields) {
        emit(session.customerConn, type, fields);
        toStaff(session, type, fields);
    }

    /** Tin nội bộ: chỉ nhân viên phụ trách và quản lý đang xem, KHÔNG gửi cho khách. */
    public static void internalMessage(Session session, Map<String, Object> message) {
        toStaff(session, "message", "sessionId", session.id, "message", message);
    }

    /** Nhân viên phụ trách và quản lý nào đang mở xem cuộc chat này. */
    private static void toStaff(Session session, String type, Object... fields) {
        emit(agentConn(session), type, fields);
        for (Agent agent : AgentModel.findAll()) {
            if (session.id.equals(agent.watchingId)) {
                emit(agent.conn, type, fields);
            }
        }
    }

    // ----- Thông báo, nhắc việc -----

    /** Danh sách thông báo của một nhân viên (gửi lúc đăng nhập, có thông báo mới, vừa bấm đã đọc). */
    public static void announcements(Agent agent) {
        emit(agent.conn, "announcements", "items", AnnouncementService.forAgent(agent));
    }

    /** Mọi quản lý đang online: thông báo đã gửi kèm ai đã đọc. */
    public static void sentAnnouncements() {
        List<Object> items = AnnouncementService.forManager();
        for (Agent agent : AgentModel.findAll()) {
            if (agent.role == Role.MANAGER) {
                emit(agent.conn, "sent_announcements", "items", items);
            }
        }
    }

    /** Nhắc nhân viên: khách đang chờ bạn trả lời. */
    public static void replyReminder(Session session, long minutes) {
        emit(agentConn(session), "reply_reminder", "sessionId", session.id, "customerName", session.customerName, "minutes", minutes);
    }

    /** Báo mọi quản lý: một cuộc chat để khách chờ quá lâu. */
    public static void replyOverdue(Session session, String agentName, long minutes) {
        for (Agent agent : AgentModel.findAll()) {
            if (agent.role == Role.MANAGER) {
                emit(agent.conn, "reply_overdue", "sessionId", session.id, "customerName", session.customerName,
                    "agentName", agentName, "minutes", minutes);
            }
        }
    }

    // ----- Profile -----

    /** Lưu profile xong: trả lại bản mới cho chính người đó vẽ lại. */
    public static void profileSaved(WebSocketConnection conn, Map<String, Object> profile) {
        emit(conn, "profile_saved", "profile", profile);
    }

    /** Đổi mật khẩu xong kèm token mới; token cũ không dùng được nữa. */
    public static void passwordChanged(WebSocketConnection conn, String token) {
        emit(conn, "password_changed", "token", token);
    }

    /** Khách đổi tên, ảnh, số điện thoại, email: nhân viên đang chat với khách đó thấy ngay. */
    public static void customerProfile(Session session) {
        Map<String, Object> view = ViewService.customerContact(session);
        view.put("sessionId", session.id);
        emitObject(agentConn(session), "customer_profile", view);
    }

    // ----- Gửi cho quản lý -----

    /** Danh sách cuộc chat đang diễn ra. Nhân viên không được nhận tin này. */
    public static void activeChats() {
        List<Object> items = ViewService.activeChats();
        for (Agent agent : AgentModel.findAll()) {
            if (agent.role == Role.MANAGER) {
                emit(agent.conn, "active_chats", "items", items);
            }
        }
    }

    public static void chatView(Agent manager, Session session) {
        Map<String, Object> view = ViewService.sessionForAgent(session);
        // Quản lý cần tên đăng nhập của khách để chặn khi khách spam
        view.put("customer", session.customer);
        emit(manager.conn, "chat_view", "session", view);
    }

    // ----- Gửi cho nhân viên, quản lý -----

    public static void loginOk(Agent agent) {
        emitObject(agent.conn, "login_ok", ViewService.login(agent));
    }

    /** Đúng mật khẩu. Trang đăng nhập cất token rồi chuyển sang trang của vai trò này. */
    public static void signedIn(WebSocketConnection conn, Role role, String token) {
        emit(conn, "signed_in", "role", role.name().toLowerCase(), "token", token);
    }

    /** Danh sách phòng vừa đổi. Khách thì tự hỏi lại vài giây một lần nên không cần báo. */
    public static void departments() {
        List<Object> items = ViewService.departmentsForStaff();
        for (Agent agent : AgentModel.findAll()) {
            emit(agent.conn, "departments", "items", items);
        }
    }

    public static void templates(Agent agent) {
        emit(agent.conn, "templates", "items", TemplateModel.toJson());
    }

    public static void allTemplates() {
        for (Agent agent : AgentModel.findAll()) {
            templates(agent);
        }
    }

    /** Câu hỏi thường gặp, chỉ quản lý cần (để sửa). */
    public static void faqs(Agent manager) {
        emit(manager.conn, "faqs", "items", FaqModel.toJson());
    }

    public static void allFaqs() {
        for (Agent agent : AgentModel.findAll()) {
            if (agent.role == Role.MANAGER) {
                faqs(agent);
            }
        }
    }

    public static void hours(Agent manager) {
        emit(manager.conn, "hours", "hours", SettingModel.hoursToJson());
    }

    public static void hoursToManagers() {
        for (Agent agent : AgentModel.findAll()) {
            if (agent.role == Role.MANAGER) {
                hours(agent);
            }
        }
    }

    public static void loginError(WebSocketConnection conn, String text) {
        emit(conn, "login_error", "message", text);
    }

    public static void loggedOut(WebSocketConnection conn, String text) {
        emit(conn, "logged_out", "message", text);
    }

    public static void error(WebSocketConnection conn, String text) {
        emit(conn, "error", "message", text);
    }

    /** Hàng đợi vừa đổi: báo số thứ tự mới cho khách, báo danh sách mới cho nhân viên. */
    public static void queues() {
        for (Department department : DepartmentModel.findAll()) {
            for (String sessionId : QueueModel.findByDepartment(department.id)) {
                status(SessionModel.findById(sessionId));
            }
        }
        for (Agent agent : AgentModel.findAll()) {
            if (agent.online) {
                emit(agent.conn, "queue", "items", ViewService.queue(agent));
            }
        }
    }

    public static void agents() {
        for (Agent agent : AgentModel.findAll()) {
            if (agent.online) {
                emit(agent.conn, "agents", "agents", ViewService.agents(agent));
            }
        }
    }

    public static void notes(Agent agent) {
        emit(agent.conn, "notes", "items", ViewService.notes(agent));
    }

    public static void allNotes() {
        for (Agent agent : AgentModel.findAll()) {
            if (agent.online) {
                notes(agent);
            }
        }
    }

    // ----- Hàm phụ -----

    private static WebSocketConnection agentConn(Session session) {
        if (session.status != SessionStatus.ACTIVE) {
            return null;
        }
        return AgentModel.findByUsername(session.agent).conn;
    }

    /** emit(conn, "typing", "typing", true) -> gửi {type: "typing", typing: true} */
    private static void emit(WebSocketConnection conn, String type, Object... fields) {
        emitObject(conn, type, Json.obj(fields));
    }

    /** Người đó đang offline thì conn là null, bỏ qua. */
    private static void emitObject(WebSocketConnection conn, String type, Map<String, Object> fields) {
        if (conn == null) {
            return;
        }
        Map<String, Object> event = Json.obj("type", type);
        event.putAll(fields);
        conn.send(Json.stringify(event));
    }
}
