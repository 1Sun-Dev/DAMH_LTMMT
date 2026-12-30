package controllers;

import entities.Session;
import express.Request;
import express.Response;
import services.ChatService;
import services.HistoryService;
import services.MessageService;
import services.QueueService;
import services.SeenService;
import services.SessionService;
import services.TransferService;
import services.ViewService;
import java.util.List;

public final class ChatController {
    private ChatController() {}

    public static void sendMessage(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        String text = Input.message(req, "text");
        String cid = Input.id(req, "cid");
        long replyTo = req.number("replyTo");
        Session session = SessionService.findForUser(req.user, sessionId);
        ChatService.sendMessage(req.user, session, text, cid, replyTo);
    }

    /** Không gửi reaction là bỏ cảm xúc đã thả. */
    public static void react(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        long messageId = req.number("messageId");
        String reaction = Input.id(req, "reaction");
        Session session = SessionService.findForUser(req.user, sessionId);
        MessageService.react(req.user, session, messageId, reaction);
    }

    public static void recall(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        long messageId = req.number("messageId");
        Session session = SessionService.findForUser(req.user, sessionId);
        MessageService.recall(req.user, session, messageId);
    }

    /** messageId = 0 là bỏ ghim. */
    public static void pin(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        long messageId = req.number("messageId");
        Session session = SessionService.findForUser(req.user, sessionId);
        MessageService.pin(session, messageId);
    }

    /** Nhân viên đang tiếp khách xem các cuộc chat khác của khách đó. */
    public static void customerHistory(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        Session session = SessionService.findForStaff(req.user, sessionId);
        List<Session> others = HistoryService.findForStaff(session);
        res.send("customer_history", "sessionId", session.id, "sessions", ViewService.historyForStaff(others));
    }

    public static void typing(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        boolean typing = req.bool("typing");
        Session session = SessionService.findForUser(req.user, sessionId);
        ChatService.typing(req.user, session, typing);
    }

    public static void seen(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        long upTo = req.number("upTo");
        Session session = SessionService.findForUser(req.user, sessionId);
        SeenService.markSeen(req.user, session, upTo);
    }

    public static void end(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        Session session = SessionService.findForUser(req.user, sessionId);
        SessionService.end(req.user, session);
    }

    /** Nhân viên tự chọn một khách trong hàng đợi. */
    public static void pickWaiting(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        QueueService.pick(req.user, sessionId);
    }

    /** Có toDepartment thì chuyển sang phòng khác, không thì chuyển cho đúng người trong "to". */
    public static void transfer(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        String toDepartment = Input.id(req, "toDepartment");
        String toUsername = Input.username(req, "to");
        Session session = SessionService.findForUser(req.user, sessionId);

        if (toDepartment != null) {
            TransferService.toDepartment(session, toDepartment);
        } else {
            TransferService.toAgent(session, toUsername);
        }
    }
}
