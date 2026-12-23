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
        ManagerService.createAgent(username, name, password, department);
        res.send("agent_saved", "username", username);
    }

    public static void setDisabled(Request req, Response res) {
        String username = Input.username(req, "username");
        boolean disabled = req.bool("disabled");
        ManagerService.setDisabled(username, disabled);
        res.send("agent_saved", "username", username);
    }

    public static void watchChat(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        ManagerService.watchChat(req.user, sessionId);
    }

    public static void unwatchChat(Request req, Response res) {
        ManagerService.unwatchChat(req.user);
    }

    public static void assignChat(Request req, Response res) {
        String sessionId = Input.id(req, "sessionId");
        String toUsername = Input.username(req, "to");
        ManagerService.assignChat(sessionId, toUsername);
    }
}
