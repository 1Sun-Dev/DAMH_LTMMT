package services;

import configs.Config;
import entities.Agent;
import entities.Department;
import entities.EndReason;
import entities.Role;
import entities.Session;
import entities.SessionStatus;
import models.AgentModel;
import models.DepartmentModel;
import models.SessionModel;
import utils.DateUtil;
import utils.Json;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Báo cáo cho quản lý: đếm và tính trung bình từ bảng sessions. Tính lại mỗi lần xem nên không lưu gì thêm. */
public final class ReportService {
    /** Một dòng số liệu: của cả kỳ, một ngày, một phòng, hoặc một nhân viên. */
    private static final class Stats {
        String name;
        /** Mọi cuộc chat bắt đầu trong kỳ. */
        int total;
        /** Đã có nhân viên tiếp. */
        int served;
        /** Khách rời đi khi chưa ai tiếp. */
        int missed;
        /** Khách để lại lời nhắn thay vì chờ. */
        int noted;
        long waitSum;
        int waitCount;
        long replySum;
        int replyCount;
        int ratingSum;
        int ratingCount;
        /** Thời gian xử lý: từ lúc nhân viên nhận tới lúc kết thúc, chỉ tính cuộc đã xong. */
        long handleSum;
        int handleCount;
        long handleMax;
        /** Số lần nhân viên bị nhắc vì để khách chờ trả lời quá lâu. */
        int reminders;
    }

    private ReportService() {}

    public static Map<String, Object> create(LocalDate from, LocalDate to) {
        Stats all = new Stats();
        Map<String, Stats> days = createDays(from, to);
        Map<String, Stats> departments = createDepartments();
        Map<String, Stats> agents = createAgents();
        List<Session> rated = new ArrayList<>();

        for (Session session : SessionModel.findAll()) {
            LocalDate day = DateUtil.dayOf(session.createdAt);
            if (day.isBefore(from) || day.isAfter(to)) {
                continue;
            }
            add(all, session);
            add(days.get(day.toString()), session);
            add(departments.get(session.department), session);
            add(agentRow(agents, session.agent), session);
            if (session.rating > 0) {
                rated.add(session);
            }
        }

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("from", from.toString());
        report.put("to", to.toString());
        report.put("total", view(all));
        report.put("days", views(days));
        report.put("departments", views(departments));
        report.put("agents", views(agents));
        report.put("comments", comments(rated));
        return report;
    }

    // ----- Chuẩn bị các dòng trống, để ngày không có khách vẫn hiện số 0 -----

    private static Map<String, Stats> createDays(LocalDate from, LocalDate to) {
        Map<String, Stats> days = new LinkedHashMap<>();
        LocalDate day = from;
        while (!day.isAfter(to)) {
            days.put(day.toString(), named(day.toString()));
            day = day.plusDays(1);
        }
        return days;
    }

    private static Map<String, Stats> createDepartments() {
        Map<String, Stats> departments = new LinkedHashMap<>();
        for (Department department : DepartmentModel.findAll()) {
            departments.put(department.id, named(department.name));
        }
        return departments;
    }

    private static Map<String, Stats> createAgents() {
        Map<String, Stats> agents = new LinkedHashMap<>();
        for (Agent agent : AgentModel.findAll()) {
            if (agent.role == Role.AGENT) {
                agents.put(agent.username, named(agent.name));
            }
        }
        return agents;
    }

    /**
     * Dòng của người phụ trách. Quản lý không có dòng sẵn (không nhận khách thường xuyên),
     * nên chỉ thêm khi quản lý đã tiếp quản cuộc chat nào đó trong kỳ.
     */
    private static Stats agentRow(Map<String, Stats> agents, String username) {
        if (username == null) {
            return null;
        }
        Stats row = agents.get(username);
        if (row != null) {
            return row;
        }
        Agent agent = AgentModel.findByUsername(username);
        if (agent == null) {
            return null;
        }
        row = named(agent.name + " (quản lý)");
        agents.put(username, row);
        return row;
    }

    private static Stats named(String name) {
        Stats stats = new Stats();
        stats.name = name;
        return stats;
    }

    // ----- Cộng dồn -----

    /** stats là null khi cuộc chat không thuộc dòng nào, ví dụ chưa có nhân viên. */
    private static void add(Stats stats, Session session) {
        if (stats == null) {
            return;
        }
        stats.total = stats.total + 1;
        stats.reminders = stats.reminders + session.reminders;
        addOutcome(stats, session);
        addTimes(stats, session);
        addHandling(stats, session);
        if (session.rating > 0) {
            stats.ratingSum = stats.ratingSum + session.rating;
            stats.ratingCount = stats.ratingCount + 1;
        }
    }

    private static void addOutcome(Stats stats, Session session) {
        if (session.agent != null) {
            stats.served = stats.served + 1;
            return;
        }
        // Còn đang chờ thì chưa biết kết cục, chưa đếm vào đâu
        if (session.status != SessionStatus.ENDED) {
            return;
        }
        if (session.endReason == EndReason.NOTE) {
            stats.noted = stats.noted + 1;
        } else {
            stats.missed = stats.missed + 1;
        }
    }

    private static void addTimes(Stats stats, Session session) {
        // Phiên từ bản cũ không ghi lúc được nhận thì không tính được
        if (session.acceptedAt == 0) {
            return;
        }
        stats.waitSum = stats.waitSum + (session.acceptedAt - session.createdAt);
        stats.waitCount = stats.waitCount + 1;

        long repliedAt = findFirstReply(session);
        if (repliedAt == 0) {
            return;
        }
        stats.replySum = stats.replySum + (repliedAt - session.acceptedAt);
        stats.replyCount = stats.replyCount + 1;
    }

    /** Cuộc đã kết thúc và từng có người nhận thì mới biết đã xử lý mất bao lâu. */
    private static void addHandling(Stats stats, Session session) {
        boolean finished = session.status == SessionStatus.ENDED && session.endedAt > 0;
        if (!finished || session.acceptedAt == 0) {
            return;
        }
        long handleMs = session.endedAt - session.acceptedAt;
        stats.handleSum = stats.handleSum + handleMs;
        stats.handleCount = stats.handleCount + 1;
        if (handleMs > stats.handleMax) {
            stats.handleMax = handleMs;
        }
    }

    /** Lúc nhân viên nhắn câu đầu tiên. 0 = chưa nhắn câu nào. */
    private static long findFirstReply(Session session) {
        for (Map<String, Object> message : session.messages) {
            if ("agent".equals(Json.str(message, "from"))) {
                return Json.num(message, "ts", 0);
            }
        }
        return 0;
    }

    // ----- Đổi sang dạng gửi về trình duyệt -----

    private static List<Object> views(Map<String, Stats> rows) {
        List<Object> views = new ArrayList<>();
        for (Map.Entry<String, Stats> row : rows.entrySet()) {
            Map<String, Object> view = view(row.getValue());
            view.put("id", row.getKey());
            views.add(view);
        }
        return views;
    }

    private static Map<String, Object> view(Stats stats) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("name", stats.name);
        view.put("total", stats.total);
        view.put("served", stats.served);
        view.put("missed", stats.missed);
        view.put("noted", stats.noted);
        view.put("avgWaitMs", average(stats.waitSum, stats.waitCount));
        view.put("avgReplyMs", average(stats.replySum, stats.replyCount));
        view.put("avgHandleMs", average(stats.handleSum, stats.handleCount));
        view.put("maxHandleMs", stats.handleCount == 0 ? null : stats.handleMax);
        view.put("reminders", stats.reminders);
        view.put("ratingAvg", averageRating(stats));
        view.put("ratingCount", stats.ratingCount);
        return view;
    }

    /** Không có gì để tính thì là null, không phải 0: "chưa có số liệu" khác với "không phải chờ". */
    private static Long average(long sum, int count) {
        if (count == 0) {
            return null;
        }
        return sum / count;
    }

    /** Làm tròn một chữ số thập phân. */
    private static Double averageRating(Stats stats) {
        if (stats.ratingCount == 0) {
            return null;
        }
        double average = (double) stats.ratingSum / stats.ratingCount;
        return Math.round(average * 10) / 10.0;
    }

    /** Đánh giá mới nhất trước. */
    private static List<Object> comments(List<Session> rated) {
        Comparator<Session> oldFirst = Comparator.comparingLong(session -> session.endedAt);
        rated.sort(oldFirst.reversed());

        List<Object> rows = new ArrayList<>();
        for (Session session : rated) {
            if (rows.size() == Config.maxReportComments) {
                break;
            }
            rows.add(ViewService.record(session));
        }
        return rows;
    }
}
