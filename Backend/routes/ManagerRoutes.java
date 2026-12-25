package routes;

import controllers.ManagerController;
import controllers.MonitorController;
import middlewares.Auth;
import express.Router;

/** Việc của quản lý: thêm, khóa tài khoản nhân viên; xem và giao lại cuộc chat; giám sát mạng. */
final class ManagerRoutes {
    private ManagerRoutes() {}

    static void register(Router router) {
        router.onSlow("agent_create", Auth::manager, ManagerController::createAgent);
        router.on("agent_set_disabled", Auth::manager, ManagerController::setDisabled);
        router.on("chat_watch", Auth::manager, ManagerController::watchChat);
        router.on("chat_unwatch", Auth::manager, ManagerController::unwatchChat);
        router.on("chat_assign", Auth::manager, ManagerController::assignChat);
        router.on("monitor_start", Auth::manager, MonitorController::start);
        router.on("monitor_stop", Auth::manager, MonitorController::stop);
    }
}
