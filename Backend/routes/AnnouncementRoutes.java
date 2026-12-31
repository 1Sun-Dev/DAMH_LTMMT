package routes;

import controllers.AnnouncementController;
import express.Router;
import middlewares.Auth;

/** Quản lý gửi thông báo, nhân viên đánh dấu đã đọc. */
final class AnnouncementRoutes {
    private AnnouncementRoutes() {}

    static void register(Router router) {
        router.on("announce", Auth::manager, AnnouncementController::send);
        router.on("announcement_read", Auth::agent, AnnouncementController::markRead);
    }
}
