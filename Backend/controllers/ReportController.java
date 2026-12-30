package controllers;

import constants.Limits;
import entities.Session;
import express.Request;
import express.Response;
import services.AuditService;
import services.RecordService;
import services.ReportService;
import services.ViewService;
import utils.DateUtil;
import java.time.LocalDate;
import java.util.List;

/** Quản lý xem lại: tra cứu chat cũ, báo cáo, nhật ký thao tác. */
public final class ReportController {
    private ReportController() {}

    /** Mọi điều kiện đều không bắt buộc, trừ khoảng ngày. */
    public static void search(Request req, Response res) {
        LocalDate from = Input.date(req, "from");
        LocalDate to = Input.date(req, "to");
        RecordService.Filter filter = new RecordService.Filter();
        filter.text = Input.optional(req, "text", Limits.SEARCH);
        filter.department = Input.id(req, "department");
        filter.agent = Input.id(req, "agent");
        filter.from = DateUtil.startOf(from);
        filter.before = DateUtil.startOf(to.plusDays(1));

        List<Session> found = RecordService.search(filter);
        List<Session> page = RecordService.firstPage(found);
        res.send("chat_results", "total", found.size(), "items", ViewService.records(page));
    }

    public static void openRecord(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        Session session = RecordService.open(req.user, sessionId);
        res.send("chat_record", "session", ViewService.recordWithMessages(session));
    }

    public static void report(Request req, Response res) {
        LocalDate from = Input.date(req, "from");
        LocalDate to = Input.date(req, "to");
        Input.checkRange(from, to);
        res.send("report", "report", ReportService.create(from, to));
    }

    public static void audit(Request req, Response res) {
        res.send("audit", "items", AuditService.findLatest());
    }
}
