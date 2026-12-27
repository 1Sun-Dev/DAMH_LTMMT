package controllers;

import entities.Session;
import express.Request;
import express.Response;
import services.ChatService;
import services.QueueService;
import services.SeenService;
import services.SessionService;
import services.TransferService;

public final class ChatController {
    private ChatController() {}

    public static void sendMessage(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        String text = Input.message(req, "text");
        String cid = Input.id(req, "cid");
        Session session = SessionService.findForUser(req.user, sessionId);
        ChatService.sendMessage(req.user, session, text, cid);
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
