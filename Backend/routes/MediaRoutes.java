package routes;

import controllers.MediaController;
import express.HttpRouter;
import middlewares.TokenAuth;

/**
 * Gửi và xem ảnh, video. Đi bằng HTTP chứ không bằng WebSocket, vì tin WebSocket của đồ án tối đa 64 KB,
 * còn một video có thể tới 25 MB; HTTP có sẵn Content-Length và dễ báo tiến độ tải lên.
 */
final class MediaRoutes {
    private MediaRoutes() {}

    static void register(HttpRouter router) {
        router.on("POST", "/upload", TokenAuth::chatMember, MediaController::upload);
        router.on("GET", "/files/", TokenAuth::signedIn, MediaController::download);
        router.on("POST", "/avatar", TokenAuth::signedIn, MediaController::uploadAvatar);
    }
}
