package routes;

import controllers.AuthController;
import middlewares.Auth;
import express.Router;

/** Đăng nhập (chung cho mọi vai trò), đăng ký, đăng xuất, vào lại bằng token. */
final class AuthRoutes {
    private AuthRoutes() {}

    static void register(Router router) {
        router.onSlow("login", Auth::guest, AuthController::login);
        router.onSlow("register", Auth::guest, AuthController::register);
        router.on("logout", Auth::staffLeaving, AuthController::logout);
        router.on("resume", Auth::guest, AuthController::resume);
    }
}
