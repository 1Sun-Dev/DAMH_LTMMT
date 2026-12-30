package routes;

import controllers.ChatController;
import middlewares.Auth;
import express.Router;

/** Việc trong một phiên chat. */
final class ChatRoutes {
    private ChatRoutes() {}

    static void register(Router router) {
        router.on("msg", Auth::chatMember, ChatController::sendMessage);
        router.on("typing", Auth::chatMember, ChatController::typing);
        router.on("seen", Auth::chatMember, ChatController::seen);
        router.on("react", Auth::chatMember, ChatController::react);
        router.on("recall", Auth::chatMember, ChatController::recall);
        router.on("pin", Auth::chatMember, ChatController::pin);
        router.on("customer_history", Auth::staff, ChatController::customerHistory);
        router.on("end_session", Auth::chatMember, ChatController::end);
        router.on("queue_pick", Auth::agent, ChatController::pickWaiting);
        router.on("transfer", Auth::agent, ChatController::transfer);
    }
}
