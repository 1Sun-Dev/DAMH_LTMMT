package models;

import entities.EndReason;
import entities.Session;
import entities.SessionStatus;
import utils.Json;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bảng sessions trong db.json: mỗi phiên chat một dòng, tin nhắn nằm luôn trong dòng đó. */
public final class SessionModel {
    /** mã phiên -> phiên */
    private static final Map<String, Session> sessions = new HashMap<>();

    private SessionModel() {}

    public static List<Session> findAll() {
        return new ArrayList<>(sessions.values());
    }

    public static Session findById(String id) {
        return sessions.get(id);
    }

    /** Mọi cuộc chat chưa kết thúc của một khách, cũ trước mới sau. */
    public static List<Session> findOpen(String username) {
        List<Session> found = new ArrayList<>();
        for (Session session : sessions.values()) {
            if (session.status == SessionStatus.ENDED) {
                continue;
            }
            if (username.equals(session.customer)) {
                found.add(session);
            }
        }
        found.sort(Comparator.comparingLong(session -> session.createdAt));
        return found;
    }

    /** Mọi cuộc chat của một khách, đang mở hay đã xong, cũ trước mới sau. */
    public static List<Session> findByCustomer(String username) {
        List<Session> found = new ArrayList<>();
        for (Session session : sessions.values()) {
            if (username.equals(session.customer)) {
                found.add(session);
            }
        }
        found.sort(Comparator.comparingLong(session -> session.createdAt));
        return found;
    }

    /** Cuộc chat đang mở của khách ở một phòng. Mỗi phòng nhiều nhất một cuộc, không có thì trả null. */
    public static Session findOpenIn(String username, String department) {
        for (Session session : findOpen(username)) {
            if (department.equals(session.department)) {
                return session;
            }
        }
        return null;
    }

    public static void add(Session session) {
        sessions.put(session.id, session);
    }

    public static void save() {
        Database.save();
    }

    static List<Object> toJson() {
        List<Object> rows = new ArrayList<>();
        for (Session session : sessions.values()) {
            rows.add(toJson(session));
        }
        return rows;
    }

    static void load(Object rows) throws IOException {
        sessions.clear();
        if (rows == null) {
            return;
        }
        for (Map<String, Object> row : Json.rows(rows)) {
            loadOne(row);
        }
    }

    /** Dòng sai thì dừng hẳn: bỏ qua rồi chạy tiếp là lần ghi sau sẽ xóa mất dòng đó. */
    private static void loadOne(Map<String, Object> row) throws IOException {
        try {
            add(fromJson(row));
        } catch (RuntimeException e) {
            throw new IOException("Phiên chat " + Json.str(row, "id") + " bị sai dữ liệu: " + e.getMessage());
        }
    }

    private static Map<String, Object> toJson(Session session) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", session.id);
        row.put("customer", session.customer);
        row.put("customerName", session.customerName);
        row.put("issue", session.issue);
        row.put("department", session.department);
        row.put("agent", session.agent);
        row.put("status", session.status.name());
        row.put("endReason", session.endReason == null ? null : session.endReason.name());
        row.put("createdAt", session.createdAt);
        row.put("endedAt", session.endedAt);
        row.put("waitingSince", session.waitingSince);
        row.put("acceptedAt", session.acceptedAt);
        row.put("rating", session.rating);
        row.put("ratingComment", session.ratingComment);
        row.put("seenByCustomer", session.seenByCustomer);
        row.put("seenByAgent", session.seenByAgent);
        row.put("pinnedId", session.pinnedId);
        row.put("agentSince", session.agentSince);
        row.put("reminders", session.reminders);
        row.put("messages", session.messages);
        row.put("internal", session.internalMessages);
        return row;
    }

    private static Session fromJson(Map<String, Object> row) {
        Session session = new Session();
        session.id = Json.str(row, "id");
        session.customer = Json.str(row, "customer");
        session.customerName = Json.str(row, "customerName");
        session.issue = Json.str(row, "issue");
        session.agent = Json.str(row, "agent");
        session.status = SessionStatus.valueOf(Json.str(row, "status"));
        session.createdAt = Json.num(row, "createdAt", 0);
        session.endedAt = Json.num(row, "endedAt", 0);
        session.rating = (int) Json.num(row, "rating", 0);
        session.ratingComment = Json.str(row, "ratingComment");

        // Các trường dưới file cũ có thể chưa có
        session.waitingSince = Json.num(row, "waitingSince", session.createdAt);
        session.acceptedAt = Json.num(row, "acceptedAt", 0);
        session.seenByCustomer = Json.num(row, "seenByCustomer", 0);
        session.seenByAgent = Json.num(row, "seenByAgent", 0);
        session.pinnedId = Json.num(row, "pinnedId", 0);
        session.agentSince = Json.num(row, "agentSince", 0);
        session.reminders = (int) Json.num(row, "reminders", 0);
        session.department = readDepartment(row);
        session.endReason = readEndReason(row, session.status);

        for (Map<String, Object> message : Json.rows(row.get("messages"))) {
            addMessage(session, message);
        }
        readInternal(session, row.get("internal"));
        return session;
    }

    /** File cũ chưa có tin nội bộ thì trường internal là null. */
    private static void readInternal(Session session, Object rows) {
        if (rows == null) {
            return;
        }
        for (Map<String, Object> message : Json.rows(rows)) {
            session.internalMessages.add(message);
            rememberId(session, message);
        }
    }

    private static void addMessage(Session session, Map<String, Object> message) {
        session.messages.add(message);
        rememberId(session, message);
    }

    /** Hai danh sách dùng chung bộ đếm mã tin, nên lấy mã lớn nhất của cả hai. */
    private static void rememberId(Session session, Map<String, Object> message) {
        long id = Json.num(message, "id", 0);
        if (id > session.lastMessageId) {
            session.lastMessageId = id;
        }

        String cid = Json.str(message, "cid");
        if (cid != null) {
            session.cids.add(cid);
        }
    }

    private static String readDepartment(Map<String, Object> row) {
        String department = Json.str(row, "department");
        if (DepartmentModel.exists(department)) {
            return department;
        }
        return DepartmentModel.findDefault().id;
    }

    private static EndReason readEndReason(Map<String, Object> row, SessionStatus status) {
        if (status != SessionStatus.ENDED) {
            return null;
        }
        String reason = Json.str(row, "endReason");
        if (reason == null) {
            return EndReason.ENDED;
        }
        return EndReason.valueOf(reason);
    }
}
