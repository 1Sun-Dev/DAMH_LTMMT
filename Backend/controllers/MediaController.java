package controllers;

import constants.HttpStatus;
import entities.MediaFile;
import entities.User;
import net.HttpExchange;
import services.MediaService;
import java.io.IOException;
import java.util.Map;

/** Tải ảnh/video lên (POST /upload) và xem lại (GET /files/<mã>). Giống controller của Express cho route HTTP. */
public final class MediaController {
    private static final String FILES_PREFIX = "/files/";

    private MediaController() {}

    /**
     * POST /upload?session=<mã phiên>
     * Header: Authorization (token), Content-Type (loại file), Content-Length (dung lượng),
     *         X-Client-Id (mã tin do trình duyệt đặt, để gửi lại không bị trùng). Phần thân là nội dung file.
     */
    public static void upload(HttpExchange exchange, User user) throws IOException {
        String sessionId = Input.id(exchange.query("session"));
        String cid = Input.id(exchange.header("x-client-id"));
        String mime = Input.mimeType(exchange.header("content-type"));
        long size = exchange.contentLength();

        Map<String, Object> result = MediaService.upload(user, sessionId, mime, size, cid, exchange.body());
        exchange.discardBody(size); // gửi trùng thì server không cần nội dung file, đọc bỏ cho trình duyệt gửi xong
        exchange.sendJson(HttpStatus.OK, result);
    }

    /** POST /avatar: đổi ảnh đại diện của chính mình. Header như /upload, không cần mã phiên. */
    public static void uploadAvatar(HttpExchange exchange, User user) throws IOException {
        String mime = Input.mimeType(exchange.header("content-type"));
        long size = exchange.contentLength();
        Map<String, Object> result = MediaService.uploadAvatar(user, mime, size, exchange.body());
        exchange.sendJson(HttpStatus.OK, result);
    }

    /** GET /files/<mã file>, header Authorization. */
    public static void download(HttpExchange exchange, User user) throws IOException {
        String fileId = Input.fileId(exchange.path().substring(FILES_PREFIX.length()));
        MediaFile file = MediaService.open(user, fileId);
        exchange.sendFile(MediaService.pathOf(file), file.mime, file.size);
    }
}
