package routes;

import controllers.ChatController;
import middlewares.Auth;
import express.Router;

/** Việc trong một phiên chat. */
final class ChatRoutes {
    private ChatRoutes() {}

    static void register(Router router) {
        router.on("msg", Auth::signedIn, ChatController::sendMessage);
        router.on("typing", Auth::signedIn, ChatController::typing);
        router.on("end_session", Auth::signedIn, ChatController::end);
        router.on("transfer", Auth::agent, ChatController::transfer);
    }
}
