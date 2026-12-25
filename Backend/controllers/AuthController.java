package controllers;

import constants.Errors;
import constants.Limits;
import express.Request;
import express.Response;
import services.AuthService;

/** Đọc req, gọi service, trả res. */
public final class AuthController {
    private AuthController() {}

    public static void login(Request req, Response res) {
        String username = Input.username(req, "username");
        String password = Input.password(req, "password");
        AuthService.login(req.conn, username, password);
    }

    public static void register(Request req, Response res) {
        String username = Input.newUsername(req, "username");
        String name = Input.line(req, "name", Limits.NAME, Errors.NAME_INVALID);
        String password = Input.newPassword(req, "password");
        AuthService.register(req.conn, username, name, password);
    }

    public static void logout(Request req, Response res) {
        AuthService.logout(req.user.id);
        res.send("logged_out");
    }

    public static void resume(Request req, Response res) {
        String token = Input.id(req, "token");
        boolean found = AuthService.resume(req.conn, token);
        if (!found) {
            res.send("resume_failed");
        }
    }
}
