package routes;

import controllers.ShiftController;
import express.Router;
import middlewares.Auth;

/** Ca trực của nhân viên: tạm nghỉ và nhận khách lại. */
final class ShiftRoutes {
    private ShiftRoutes() {}

    static void register(Router router) {
        router.on("set_paused", Auth::agent, ShiftController::setPaused);
    }
}
