package routes;

import controllers.SettingController;
import express.Router;
import middlewares.Auth;

/** Mục Cài đặt của quản lý: phòng ban, giờ làm việc, câu mẫu, chặn khách. */
final class SettingRoutes {
    private SettingRoutes() {}

    static void register(Router router) {
        router.on("department_create", Auth::manager, SettingController::createDepartment);
        router.on("department_rename", Auth::manager, SettingController::renameDepartment);
        router.on("department_hide", Auth::manager, SettingController::hideDepartment);
        router.on("hours_save", Auth::manager, SettingController::saveHours);
        router.on("template_save", Auth::manager, SettingController::saveTemplate);
        router.on("template_remove", Auth::manager, SettingController::removeTemplate);
        router.on("faq_save", Auth::manager, SettingController::saveFaq);
        router.on("faq_remove", Auth::manager, SettingController::removeFaq);
        router.on("customer_block", Auth::manager, SettingController::blockCustomer);
        router.on("customer_unblock", Auth::manager, SettingController::unblockCustomer);
        router.on("blocked_customers", Auth::manager, SettingController::blockedCustomers);
    }
}
