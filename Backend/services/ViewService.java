package services;

import entities.Agent;
import entities.Customer;
import entities.Department;
import entities.Note;
import entities.Role;
import entities.Session;
import entities.SessionStatus;
import models.AgentModel;
import models.CustomerModel;
import models.DepartmentModel;
import models.NoteModel;
import models.QueueModel;
import models.SessionModel;
import utils.Json;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Chọn những trường mà mỗi bên được xem, trước khi gửi về client. */
public final class ViewService {
    private ViewService() {}

    /** Nhân viên chỉ thấy phòng mình, quản lý thấy mọi phòng. */
    public static boolean canSee(Agent agent, String department) {
        if (agent.role == Role.MANAGER) {
            return true;
        }
        return department.equals(agent.department);
    }

    /**
     * Danh sách phòng cho khách chọn, username là null nếu chưa đăng nhập.
     * Phòng đã ẩn thì không hiện, trừ khi khách này đang có cuộc chat ở đó, để họ còn đường quay lại.
     */
    public static List<Object> departmentsForCustomer(String username) {
        List<Object> rows = new ArrayList<>();
        for (Department department : DepartmentModel.findAll()) {
            boolean chatting = username != null && SessionModel.findOpenIn(username, department.id) != null;
            if (!department.hidden || chatting) {
                rows.add(departmentRow(department));
            }
        }
        return rows;
    }

    /** Nhân viên và quản lý thấy cả phòng đã ẩn, vì khách và đồng nghiệp ở đó vẫn còn. */
    public static List<Object> departmentsForStaff() {
        List<Object> rows = new ArrayList<>();
        for (Department department : DepartmentModel.findAll()) {
            Map<String, Object> row = departmentRow(department);
            row.put("hidden", department.hidden);
            rows.add(row);
        }
        return rows;
    }

    private static Map<String, Object> departmentRow(Department department) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", department.id);
        row.put("name", department.name);
        row.put("online", QueueService.hasAgentOnline(department.id));
        row.put("waiting", QueueModel.findByDepartment(department.id).size());
        return row;
    }

    // ----- Quản lý tra cứu chat đã kết thúc -----

    public static List<Object> records(List<Session> sessions) {
        List<Object> rows = new ArrayList<>();
        for (Session session : sessions) {
            rows.add(record(session));
        }
        return rows;
    }

    /** Một dòng kết quả, chưa kèm tin nhắn. */
    public static Map<String, Object> record(Session session) {
        Agent agent = AgentModel.findByUsername(session.agent);
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", session.id);
        row.put("customer", session.customer);
        row.put("customerName", session.customerName);
        row.put("issue", session.issue);
        row.put("departmentName", departmentName(session.department));
        row.put("agentName", agent == null ? null : agent.name);
        row.put("createdAt", session.createdAt);
        row.put("endedAt", session.endedAt);
        row.put("endReason", session.endReason == null ? null : session.endReason.name().toLowerCase());
        row.put("rating", session.rating);
        row.put("ratingComment", session.ratingComment);
        return row;
    }

    /** Đủ để vẽ lại khung chat. */
    public static Map<String, Object> recordWithMessages(Session session) {
        Map<String, Object> row = record(session);
        row.put("pinnedId", session.pinnedId);
        row.put("messages", messagesForStaff(session));
        return row;
    }

    public static List<Object> blockedCustomers(List<Customer> customers) {
        List<Object> rows = new ArrayList<>();
        for (Customer customer : customers) {
            Map<String, Object> row = Json.obj(
                "username", customer.username,
                "name", customer.name,
                "reason", customer.blockReason,
                "blockedAt", customer.blockedAt
            );
            rows.add(row);
        }
        return rows;
    }

    /** Trạng thái phiên, gửi cho khách. */
    public static Map<String, Object> status(Session session) {
        Agent agent = AgentModel.findByUsername(session.agent);
        Department department = DepartmentModel.findById(session.department);

        Map<String, Object> view = new LinkedHashMap<>();
        view.put("status", session.status.name().toLowerCase());
        view.put("position", QueueModel.positionOf(session.department, session.id));
        view.put("agentName", agent == null ? null : agent.name);
        view.put("agentAvatar", agent == null ? null : agent.avatar);
        view.put("agentOnline", agent != null && agent.online);
        view.put("rating", session.rating);
        view.put("department", department.id);
        view.put("departmentName", department.name);
        view.put("deptOnline", QueueService.hasAgentOnline(department.id));
        view.put("endReason", session.endReason == null ? null : session.endReason.name().toLowerCase());
        view.put("canRate", canRate(session));
        return view;
    }

    /** Toàn bộ phiên, gửi cho khách. */
    public static Map<String, Object> sessionForCustomer(Session session) {
        Map<String, Object> view = status(session);
        view.put("id", session.id);
        view.put("name", session.customerName);
        view.put("issue", session.issue);
        view.put("seenByAgent", session.seenByAgent);
        view.put("seenByCustomer", session.seenByCustomer);
        view.put("pinnedId", session.pinnedId);
        view.put("messages", session.messages);
        return view;
    }

    /** Khách đang mở những cuộc nào, ở phòng nào. */
    public static List<Object> openSessions(List<Session> sessions) {
        List<Object> rows = new ArrayList<>();
        for (Session session : sessions) {
            rows.add(Json.obj("id", session.id, "department", session.department));
        }
        return rows;
    }

    /** Các cuộc chat cũ, gửi cho chính khách đó xem lại. */
    public static List<Object> history(List<Session> sessions) {
        List<Object> rows = new ArrayList<>();
        for (Session session : sessions) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", session.id);
            row.put("createdAt", session.createdAt);
            row.put("messages", session.messages);
            rows.add(row);
        }
        return rows;
    }

    /** Các cuộc khác của khách, gửi cho nhân viên đang tiếp: ghi rõ phòng nào và còn mở hay không. */
    public static List<Object> historyForStaff(List<Session> sessions) {
        List<Object> rows = new ArrayList<>();
        for (Session session : sessions) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", session.id);
            row.put("createdAt", session.createdAt);
            row.put("departmentName", departmentName(session.department));
            row.put("open", session.status != SessionStatus.ENDED);
            row.put("messages", messagesForStaff(session));
            rows.add(row);
        }
        return rows;
    }

    /** Toàn bộ phiên, gửi cho nhân viên. */
    public static Map<String, Object> sessionForAgent(Session session) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", session.id);
        view.putAll(customerContact(session));
        view.put("issue", session.issue);
        view.put("department", session.department);
        view.put("createdAt", session.createdAt);
        view.put("customerOnline", session.customerConn != null);
        view.put("agentSince", session.agentSince);
        view.put("seenByAgent", session.seenByAgent);
        view.put("seenByCustomer", session.seenByCustomer);
        view.put("pinnedId", session.pinnedId);
        view.put("agent", session.agent); // quản lý đã tiếp quản thì biết cuộc này là của mình
        view.put("messages", messagesForStaff(session));
        return view;
    }

    /**
     * Tin cho nhân viên và quản lý: tin thường cộng tin nội bộ, xếp theo mã tin (cũng là thứ tự thời gian).
     * Chỉ dùng ở các view của nhân viên, quản lý; view của khách dùng thẳng session.messages.
     */
    static List<Map<String, Object>> messagesForStaff(Session session) {
        List<Map<String, Object>> all = new ArrayList<>(session.messages);
        all.addAll(session.internalMessages);
        all.sort(Comparator.comparingLong(message -> Json.num(message, "id", 0)));
        return all;
    }

    /**
     * Tên, ảnh, số điện thoại, email của khách trong một phiên: chỉ gửi cho nhân viên phụ trách và quản lý,
     * để gọi lại khi cần. Phiên của bản cũ chưa có tài khoản khách thì chỉ có tên.
     */
    public static Map<String, Object> customerContact(Session session) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("customerName", session.customerName);
        Customer customer = null;
        if (session.customer != null) {
            customer = CustomerModel.findByUsername(session.customer);
        }
        view.put("customerAvatar", customer == null ? null : customer.avatar);
        view.put("customerPhone", customer == null ? "" : customer.phone);
        view.put("customerEmail", customer == null ? "" : customer.email);
        return view;
    }

    /** Thông tin gửi về ngay khi đăng nhập xong. */
    public static Map<String, Object> login(Agent agent) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("token", agent.token);
        view.put("username", agent.username);
        view.put("name", agent.name);
        view.put("phone", agent.phone);
        view.put("email", agent.email);
        view.put("avatar", agent.avatar);
        view.put("role", agent.role.name().toLowerCase());
        view.put("department", agent.department);
        view.put("departmentName", departmentName(agent.department));
        view.put("mustChangePassword", agent.mustChangePassword);
        view.put("departments", departmentsForStaff());
        view.put("maxSessions", agent.maxSessions);
        view.put("sessions", sessionsOf(agent));
        return view;
    }

    /** Khách đang chờ mà người này được xem. */
    public static List<Object> queue(Agent viewer) {
        List<Object> rows = new ArrayList<>();
        for (Department department : DepartmentModel.findAll()) {
            if (canSee(viewer, department.id)) {
                addWaiting(rows, department.id, viewer);
            }
        }
        return rows;
    }

    /** Mọi cuộc chat đang diễn ra, gửi cho quản lý. Không kèm tin nhắn, muốn đọc thì phải mở xem. */
    public static List<Object> activeChats() {
        List<Object> rows = new ArrayList<>();
        for (Agent agent : AgentModel.findAll()) {
            for (String sessionId : agent.sessionIds) {
                Session session = SessionModel.findById(sessionId);
                rows.add(activeChat(session, agent));
            }
        }
        return rows;
    }

    private static Map<String, Object> activeChat(Session session, Agent agent) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("sessionId", session.id);
        row.put("customer", session.customer);
        row.put("name", session.customerName);
        row.put("customerAvatar", customerContact(session).get("customerAvatar"));
        row.put("issue", session.issue);
        row.put("department", session.department);
        row.put("agent", agent.username);
        row.put("agentName", agent.name);
        row.put("agentAvatar", agent.avatar);
        row.put("overdue", ReminderService.isOverdue(session)); // khách chờ trả lời quá lâu, đã báo quản lý
        row.put("agentOnline", agent.online);
        return row;
    }

    /** Quản lý thấy thêm người bị khóa và điểm đánh giá. */
    public static List<Object> agents(Agent viewer) {
        List<Object> rows = new ArrayList<>();
        for (Agent agent : AgentModel.findAll()) {
            if (agent.role != Role.AGENT) {
                continue;
            }
            if (viewer.role == Role.MANAGER) {
                rows.add(agentForManager(agent));
            } else if (!agent.disabled) {
                rows.add(agentForAgent(agent));
            }
        }
        return rows;
    }

    /** Lời nhắn chưa xử lý mà người này được xem. */
    public static List<Object> notes(Agent viewer) {
        List<Object> rows = new ArrayList<>();
        for (Note note : NoteModel.findOpen()) {
            if (canSee(viewer, note.department)) {
                rows.add(noteView(note));
            }
        }
        return rows;
    }

    private static void addWaiting(List<Object> rows, String department, Agent viewer) {
        for (String sessionId : QueueModel.findByDepartment(department)) {
            Session session = SessionModel.findById(sessionId);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("sessionId", session.id);
            row.put("name", session.customerName);
            row.put("issue", session.issue);
            row.put("department", session.department);
            row.put("since", session.waitingSince);
            row.put("online", session.customerConn != null);
            // Tên đăng nhập chỉ cho quản lý, để đếm một khách nhắn nhiều phòng là một người
            if (viewer.role == Role.MANAGER) {
                row.put("customer", session.customer);
            }
            rows.add(row);
        }
    }

    private static Map<String, Object> agentForAgent(Agent agent) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("username", agent.username);
        row.put("name", agent.name);
        row.put("avatar", agent.avatar);
        row.put("department", agent.department);
        // Đang bị bắt đổi mật khẩu thì chưa làm việc được, đồng nghiệp thấy như chưa online
        row.put("online", agent.online && !agent.mustChangePassword);
        row.put("paused", agent.paused);
        row.put("load", agent.sessionIds.size());
        row.put("max", agent.maxSessions);
        return row;
    }

    private static Map<String, Object> agentForManager(Agent agent) {
        Map<String, Object> row = agentForAgent(agent);
        row.put("disabled", agent.disabled);
        row.put("phone", agent.phone); // số điện thoại, email của nhân viên chỉ quản lý thấy
        row.put("email", agent.email);
        row.put("ratingAvg", averageRating(agent));
        row.put("ratingCount", agent.ratingCount);
        return row;
    }

    private static Map<String, Object> noteView(Note note) {
        return Json.obj(
            "id", note.id,
            "department", note.department,
            "name", note.name,
            "contact", note.contact,
            "issue", note.issue,
            "text", note.text,
            "ts", note.ts
        );
    }

    private static List<Object> sessionsOf(Agent agent) {
        List<Object> rows = new ArrayList<>();
        for (String sessionId : agent.sessionIds) {
            Session session = SessionModel.findById(sessionId);
            rows.add(sessionForAgent(session));
        }
        return rows;
    }

    /** Chưa ai chấm thì trả về null. Làm tròn một chữ số thập phân. */
    private static Double averageRating(Agent agent) {
        if (agent.ratingCount == 0) {
            return null;
        }
        double average = (double) agent.ratingSum / agent.ratingCount;
        return Math.round(average * 10) / 10.0;
    }

    private static boolean canRate(Session session) {
        if (session.status != SessionStatus.ENDED) {
            return false;
        }
        return session.agent != null && session.rating == 0;
    }

    private static String departmentName(String id) {
        Department department = DepartmentModel.findById(id);
        if (department == null) {
            return null;
        }
        return department.name;
    }
}
