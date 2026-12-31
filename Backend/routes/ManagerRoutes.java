package routes;

import controllers.ManagerController;
import controllers.MonitorController;
import middlewares.Auth;
import express.Router;

/** Việc của quản lý: thêm, sửa, khóa tài khoản nhân viên, đặt lại mật khẩu; xem và giao lại cuộc chat; giám sát mạng. */
final class ManagerRoutes {
    private ManagerRoutes() {}

    static void register(Router router) {
        router.onSlow("agent_create", Auth::manager, ManagerController::createAgent);
        router.on("agent_update", Auth::manager, ManagerController::updateAgent);
        router.onSlow("agent_reset_password", Auth::manager, ManagerController::resetPassword);
        router.on("agent_set_disabled", Auth::manager, ManagerController::setDisabled);
        router.on("agent_set_max", Auth::manager, ManagerController::setMaxSessions);
        router.on("chat_watch", Auth::manager, ManagerController::watchChat);
        router.on("chat_unwatch", Auth::manager, ManagerController::unwatchChat);
        router.on("chat_assign", Auth::manager, ManagerController::assignChat);
        router.on("chat_whisper", Auth::manager, ManagerController::whisper);
        router.on("chat_take_over", Auth::manager, ManagerController::takeOver);
        router.on("message_remove", Auth::manager, ManagerController::removeMessage);
        router.on("monitor_start", Auth::manager, MonitorController::start);
        router.on("monitor_stop", Auth::manager, MonitorController::stop);
    }
}
