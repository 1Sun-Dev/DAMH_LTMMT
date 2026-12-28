package middlewares;

import constants.AppError;
import constants.Errors;
import entities.Role;
import express.Request;

/** Kiểm tra vai trò trước khi vào controller. Vai trò lấy từ server, không tin thứ client gửi lên. */
public final class Auth {
    private Auth() {}

    /** Ai cũng được, kể cả chưa đăng nhập. */
    public static void anyone(Request req) {}

    /** Chỉ người chưa đăng nhập, chưa tham gia. */
    public static void guest(Request req) {
        if (req.user != null) {
            throw new AppError(Errors.ALREADY_SIGNED_IN);
        }
    }

    /** Hai bên của cuộc chat: khách và nhân viên. Quản lý chỉ xem, không nhắn thay. */
    public static void chatMember(Request req) {
        signedIn(req);
        if (req.user.role == Role.MANAGER) {
            throw new AppError(Errors.NO_PERMISSION);
        }
    }

    /** Ai đã đăng nhập cũng được (profile của chính mình). */
    public static void signedIn(Request req) {
        if (req.user == null) {
            throw new AppError(Errors.NOT_SIGNED_IN);
        }
    }

    public static void customer(Request req) {
        requireRole(req, Role.CUSTOMER);
    }

    public static void agent(Request req) {
        requireRole(req, Role.AGENT);
    }

    public static void manager(Request req) {
        requireRole(req, Role.MANAGER);
    }

    /** Nhân viên hoặc quản lý. */
    public static void staff(Request req) {
        signedIn(req);
        if (req.user.role == Role.CUSTOMER) {
            throw new AppError(Errors.NO_PERMISSION);
        }
    }

    private static void requireRole(Request req, Role role) {
        signedIn(req);
        if (req.user.role != role) {
            throw new AppError(Errors.NO_PERMISSION);
        }
    }
}
