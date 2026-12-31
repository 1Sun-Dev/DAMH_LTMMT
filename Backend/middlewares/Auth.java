package middlewares;

import constants.AppError;
import constants.Errors;
import entities.Agent;
import entities.Role;
import express.Request;
import models.AgentModel;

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

    /**
     * Người trong cuộc chat: khách, nhân viên, và quản lý ĐÃ TIẾP QUẢN cuộc đó.
     * Ở đây chỉ cần đã đăng nhập; service (SessionService.findForUser) kiểm tra tiếp cuộc chat có phải của người này không,
     * nên quản lý chưa tiếp quản thì vẫn chỉ xem, không nhắn thay nhân viên được.
     */
    public static void chatMember(Request req) {
        signedIn(req);
    }

    /** Ai đã đăng nhập cũng được (profile của chính mình). */
    public static void signedIn(Request req) {
        beforePasswordChange(req);
        Agent agent = AgentModel.findByUsername(req.user.id);
        if (agent != null && agent.mustChangePassword) {
            throw new AppError(Errors.MUST_CHANGE_PASSWORD);
        }
    }

    /** Như signedIn, nhưng người đang bị bắt đổi mật khẩu cũng vào được. Chỉ dành cho lệnh đổi mật khẩu. */
    public static void beforePasswordChange(Request req) {
        if (req.user == null) {
            throw new AppError(Errors.NOT_SIGNED_IN);
        }
    }

    /** Nhân viên, quản lý bấm đăng xuất: đang bị bắt đổi mật khẩu cũng thoát ra được. */
    public static void staffLeaving(Request req) {
        beforePasswordChange(req);
        checkStaff(req);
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
        checkStaff(req);
    }

    private static void checkStaff(Request req) {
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
