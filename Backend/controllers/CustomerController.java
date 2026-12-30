package controllers;

import constants.Errors;
import constants.Limits;
import entities.Session;
import express.Request;
import express.Response;
import services.CustomerService;
import services.HistoryService;
import services.HoursService;
import services.RatingService;
import services.SessionService;
import services.ViewService;
import java.util.List;

public final class CustomerController {
    private CustomerController() {}

    public static void departments(Request req, Response res) {
        String username = req.user == null ? null : req.user.id;
        res.send("departments", "items", ViewService.departmentsForCustomer(username), "hours", HoursService.view());
    }

    /** Tên khách lấy từ kết nối đã đăng nhập, nên không xin được lịch sử của người khác. */
    public static void history(Request req, Response res) {
        String department = Input.id(req, "department");
        List<Session> sessions = HistoryService.find(req.user.id, department);
        res.send("history", "department", department, "sessions", ViewService.history(sessions));
    }

    public static void join(Request req, Response res) {
        String issue = Input.paragraph(req, "issue", Limits.ISSUE, Errors.ISSUE_INVALID);
        String department = Input.id(req, "department");
        CustomerService.join(req.user.id, issue, department);
    }

    public static void rate(Request req, Response res) {
        int stars = Input.stars(req, "stars");
        String comment = Input.optional(req, "comment", Limits.RATING_COMMENT);
        String sessionId = Input.id(req, "sessionId");
        Session session = SessionService.findForUser(req.user, sessionId);
        RatingService.rate(session, stars, comment);
        res.send("rated", "sessionId", session.id, "stars", stars);
    }

    public static void leave(Request req, Response res) {
        CustomerService.leave(req.user.id);
        res.send("left");
    }
}
