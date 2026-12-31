package services;

import constants.Errors;
import entities.Agent;
import entities.Customer;
import entities.Role;
import entities.Session;
import entities.SessionStatus;
import entities.User;
import models.AgentModel;
import models.CustomerModel;
import models.SessionModel;
import net.WebSocketConnection;
import java.util.List;

/** Gắn một kết nối mạng với một người, và xử lý khi kết nối đó mất. */
public final class ConnectionService {
    private static final int OPENED_ELSEWHERE = 4000;

    private ConnectionService() {}

    // ----- Có kết nối -----

    public static void connectAgent(WebSocketConnection conn, Agent agent) {
        if (agent.conn != null) {
            NotifyService.error(agent.conn, Errors.SIGNED_IN_ELSEWHERE);
            closeOld(agent.conn);
        }

        agent.conn = conn;
        agent.online = true;
        agent.disconnectedAt = 0;
        agent.watchingId = null;
        conn.user = new User(agent.role, agent.username);

        NotifyService.loginOk(agent);
        NotifyService.agentPresence(agent);
        NotifyService.notes(agent);
        NotifyService.templates(agent);
        if (agent.role == Role.MANAGER) {
            NotifyService.hours(agent);
            NotifyService.sentAnnouncements();
            NotifyService.faqs(agent);
        } else {
            NotifyService.announcements(agent);
        }
        // Vừa có người trực: có thể nhận khách đang chờ
        QueueService.assignWaiting();
    }

    public static void connectCustomer(WebSocketConnection conn, Customer customer) {
        if (customer.conn != null) {
            closeOld(customer.conn);
        }

        customer.conn = conn;
        conn.user = new User(Role.CUSTOMER, customer.username);
        CustomerTokenService.renew(customer);
        CustomerModel.save();

        backToSessions(conn, customer);
    }

    /** Cho khách vào tiếp mọi cuộc chat đang mở, mỗi phòng một cuộc. */
    private static void backToSessions(WebSocketConnection conn, Customer customer) {
        List<Session> open = SessionModel.findOpen(customer.username);
        Session latest = SessionModel.findById(customer.sessionId);
        NotifyService.customerOk(customer, latest != null, open);

        // Cuộc mở gần nhất gửi trước để màn hình hiện nó. Có thể đã kết thúc, khách vẫn cần thấy để chấm sao
        if (latest != null) {
            backToSession(conn, latest);
        }
        for (Session session : open) {
            if (session != latest) {
                backToSession(conn, session);
            }
        }
        // Khách vừa có mặt lại: cuộc nào đang chờ thì có thể được nhận ngay
        QueueService.assignWaiting();
    }

    private static void backToSession(WebSocketConnection conn, Session session) {
        session.customerConn = conn;
        // Gửi lại toàn bộ lịch sử, client vẽ lại từ đầu nên không mất, không trùng tin
        NotifyService.sessionState(session);
        NotifyService.customerPresence(session);
    }

    /** Bỏ user của kết nối cũ trước, để lúc nó đóng không bị tính là mất mạng. */
    private static void closeOld(WebSocketConnection oldConn) {
        oldConn.user = null;
        oldConn.close(OPENED_ELSEWHERE, "Mở ở nơi khác");
    }

    // ----- Mất kết nối -----

    public static void disconnected(WebSocketConnection conn) {
        User user = conn.user;
        if (user == null) {
            return;
        }
        if (user.role == Role.CUSTOMER) {
            customerDisconnected(conn, user.id);
        } else {
            agentDisconnected(conn, user.id);
        }
    }

    /** Chưa trả khách về hàng đợi ngay: AgentTimeoutJob chờ thêm 30 giây, lỡ chỉ chập mạng. */
    private static void agentDisconnected(WebSocketConnection conn, String username) {
        Agent agent = AgentModel.findByUsername(username);
        if (agent == null || agent.conn != conn) {
            return;
        }

        agent.conn = null;
        agent.online = false;
        agent.disconnectedAt = System.currentTimeMillis();

        NotifyService.agentPresence(agent);
        NotifyService.queues();
        NotifyService.agents();
        NotifyService.activeChats();
    }

    private static void customerDisconnected(WebSocketConnection conn, String username) {
        Customer customer = CustomerModel.findByUsername(username);
        if (customer == null || customer.conn != conn) {
            return;
        }

        customer.conn = null;
        CustomerTokenService.renew(customer);
        CustomerModel.save();

        for (Session session : SessionModel.findOpen(username)) {
            leaveSession(session);
        }
    }

    private static void leaveSession(Session session) {
        session.customerConn = null;
        session.customerLeftAt = System.currentTimeMillis();

        NotifyService.customerPresence(session);
        if (session.status == SessionStatus.WAITING) {
            NotifyService.queues();
        }
    }

    // ----- Rời hẳn -----

    /** Dùng khi nhân viên đăng xuất hoặc bị khóa: hủy token, trả khách về hàng đợi. */
    public static void signOut(Agent agent, String textForCustomers) {
        if (agent.conn != null) {
            agent.conn.user = null;
        }
        agent.conn = null;
        agent.online = false;
        // Lần sau đăng nhập là vào ca mới, không để quên trạng thái nghỉ
        agent.paused = false;
        agent.disconnectedAt = 0;
        AgentModel.setToken(agent, null);

        QueueService.returnCustomers(agent, textForCustomers);
    }
}
