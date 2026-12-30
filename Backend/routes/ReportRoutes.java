package routes;

import controllers.ReportController;
import express.Router;
import middlewares.Auth;

/** Quản lý xem lại chuyện đã qua: tra cứu chat đã kết thúc, báo cáo, nhật ký thao tác. */
final class ReportRoutes {
    private ReportRoutes() {}

    static void register(Router router) {
        router.on("chat_search", Auth::manager, ReportController::search);
        router.on("chat_record", Auth::manager, ReportController::openRecord);
        router.on("report", Auth::manager, ReportController::report);
        router.on("audit", Auth::manager, ReportController::audit);
    }
}
