package routes;

import controllers.ProfileController;
import express.Router;
import middlewares.Auth;

/** Profile của chính mình. Ai đăng nhập cũng có, vai trò nào cũng giống nhau. */
final class ProfileRoutes {
    private ProfileRoutes() {}

    static void register(Router router) {
        router.on("profile_update", Auth::signedIn, ProfileController::update);
        // Băm mật khẩu chậm nên không giữ ổ khóa chung, service tự khóa
        router.onSlow("password_change", Auth::beforePasswordChange, ProfileController::changePassword);
        router.on("avatar_remove", Auth::signedIn, ProfileController::removeAvatar);
    }
}
