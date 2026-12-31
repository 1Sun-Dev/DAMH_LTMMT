package controllers;

import constants.Errors;
import constants.Limits;
import express.Request;
import express.Response;
import services.ManagerService;

public final class ManagerController {
    private ManagerController() {}

    public static void createAgent(Request req, Response res) {
        String username = Input.newUsername(req, "username");
        String name = Input.line(req, "name", Limits.NAME, Errors.NAME_INVALID);
        String password = Input.newPassword(req, "password");
        String department = Input.id(req, "department");
        ManagerService.createAgent(req.user, username, name, password, department);
        res.send("agent_saved", "username", username);
    }

    /** Sửa họ tên và phòng ban. Tên đăng nhập không đổi được. */
    public static void updateAgent(Request req, Response res) {
        String username = Input.username(req, "username");
        String name = Input.line(req, "name", Limits.NAME, Errors.NAME_INVALID);
        String department = Input.id(req, "department");
        ManagerService.updateAgent(req.user, username, name, department);
        res.send("saved", "kind", "staff", "message", "Đã lưu thông tin " + name + ".");
    }

    /** Nhân viên quên mật khẩu: quản lý đặt mật khẩu tạm, người đó phải tự đổi ở lần đăng nhập tới. */
    public static void resetPassword(Request req, Response res) {
        String username = Input.username(req, "username");
        String password = Input.newPassword(req, "password");
        ManagerService.resetPassword(req.user, username, password);
        String message = "Đã đặt lại mật khẩu của " + username + ". Người này phải đổi mật khẩu khi đăng nhập.";
        res.send("saved", "kind", "staff", "message", message);
    }

    public static void setDisabled(Request req, Response res) {
        String username = Input.username(req, "username");
        boolean disabled = req.bool("disabled");
        ManagerService.setDisabled(req.user, username, disabled);
        res.send("agent_saved", "username", username);
    }

    /** Chỉnh số khách tối đa máy tự giao cho một nhân viên. */
    public static void setMaxSessions(Request req, Response res) {
        String username = Input.username(req, "username");
        int max = Input.maxSessions(req, "max");
        ManagerService.setMaxSessions(req.user, username, max);
        res.send("agent_saved", "username", username);
    }

    public static void watchChat(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        ManagerService.watchChat(req.user, sessionId);
    }

    public static void unwatchChat(Request req, Response res) {
        ManagerService.unwatchChat(req.user);
    }

    /** Tin nội bộ cho nhân viên: cùng giới hạn độ dài với tin thường. */
    public static void whisper(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        String text = Input.message(req, "text");
        String cid = Input.id(req, "cid");
        ManagerService.whisper(req.user, sessionId, text, cid);
    }

    /** Gỡ một tin vi phạm. Cuộc đang diễn ra hay đã kết thúc đều được. */
    public static void removeMessage(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        long messageId = req.number("messageId");
        ManagerService.removeMessage(req.user, sessionId, messageId);
    }

    public static void takeOver(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        ManagerService.takeOver(req.user, sessionId);
    }

    public static void assignChat(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        String toUsername = Input.username(req, "to");
        ManagerService.assignChat(req.user, sessionId, toUsername);
    }
}
