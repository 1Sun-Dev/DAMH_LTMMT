package routes;

import express.Router;

/** Gắn mọi nhóm route vào router. Giống routes/index.js. */
public final class Routes {
    private Routes() {}

    public static Router create() {
        Router router = new Router();
        AuthRoutes.register(router);
        CustomerRoutes.register(router);
        ChatRoutes.register(router);
        NoteRoutes.register(router);
        ShiftRoutes.register(router);
        ManagerRoutes.register(router);
        return router;
    }
}
