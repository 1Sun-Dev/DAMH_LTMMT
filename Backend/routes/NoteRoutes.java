package routes;

import controllers.NoteController;
import middlewares.Auth;
import express.Router;

/** Lời nhắn khi không có ai trực. */
final class NoteRoutes {
    private NoteRoutes() {}

    static void register(Router router) {
        router.on("leave_note", Auth::customer, NoteController::create);
        router.on("note_done", Auth::staff, NoteController::markDone);
    }
}
