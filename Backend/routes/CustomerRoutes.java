package routes;

import controllers.CustomerController;
import middlewares.Auth;
import express.Router;

/** Việc của khách: xem phòng ban, xem lại chat cũ, vào hàng đợi, đánh giá, thoát. */
final class CustomerRoutes {
    private CustomerRoutes() {}

    static void register(Router router) {
        router.on("departments", Auth::anyone, CustomerController::departments);
        router.on("history", Auth::customer, CustomerController::history);
        router.on("customer_join", Auth::customer, CustomerController::join);
        router.on("rate", Auth::customer, CustomerController::rate);
        router.on("leave", Auth::customer, CustomerController::leave);
    }
}
