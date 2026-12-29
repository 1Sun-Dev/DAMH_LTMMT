package controllers;

import constants.Errors;
import constants.Limits;
import express.Request;
import express.Response;
import services.ProfileService;

/** Trang profile của chính người đang đăng nhập (khách, nhân viên, quản lý). */
public final class ProfileController {
    private ProfileController() {}

    /** Lưu họ tên (bắt buộc), số điện thoại và email (không bắt buộc). */
    public static void update(Request req, Response res) {
        String name = Input.line(req, "name", Limits.NAME, Errors.NAME_INVALID);
        String phone = Input.phone(req, "phone");
        String email = Input.email(req, "email");
        ProfileService.update(req.user, req.conn, name, phone, email);
    }

    /** Mật khẩu hiện tại không cắt khoảng trắng (có thể là một phần mật khẩu); mật khẩu mới phải đủ dài. */
    public static void changePassword(Request req, Response res) {
        String oldPassword = Input.password(req, "oldPassword");
        String newPassword = Input.newPassword(req, "newPassword");
        ProfileService.changePassword(req.user, req.conn, oldPassword, newPassword);
    }

    public static void removeAvatar(Request req, Response res) {
        ProfileService.removeAvatar(req.user, req.conn);
    }
}
