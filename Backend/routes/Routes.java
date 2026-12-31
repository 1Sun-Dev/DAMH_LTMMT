package routes;

import express.HttpRouter;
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
        ReportRoutes.register(router);
        SettingRoutes.register(router);
        ProfileRoutes.register(router);
        AnnouncementRoutes.register(router);
        return router;
    }

    /** Các route HTTP (tải file). Giống app.post(...) bên Express. */
    public static HttpRouter createHttp() {
        HttpRouter router = new HttpRouter();
        MediaRoutes.register(router);
        return router;
    }
}
