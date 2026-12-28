package services;

import configs.Config;
import constants.AppError;
import constants.Errors;
import constants.HttpStatus;
import entities.MediaFile;
import entities.Role;
import entities.Session;
import entities.SessionStatus;
import entities.User;
import models.Database;
import models.MediaModel;
import models.SessionModel;
import utils.Json;
import utils.TokenUtil;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Gửi ảnh, video vào cuộc chat và xem lại.
 *
 * Gửi file đi qua 3 bước, chỉ bước 1 và 3 giữ ổ khóa chung:
 *   1. (khóa)  Kiểm tra quyền, loại file, dung lượng, tốc độ gửi.
 *   2. (không khóa) Nhận file từ mạng vào file tạm: video 25 MB qua Wi-Fi mất vài giây,
 *      nếu giữ khóa thì cả hệ thống phải đứng chờ. Xong thì xem nội dung thật có đúng là ảnh/video không.
 *   3. (khóa)  Kiểm tra lại phiên (có thể vừa bị kết thúc trong lúc đang tải), cất file, thêm tin nhắn.
 */
public final class MediaService {
    private static final long MINUTE = 60_000;

    /** Tên đăng nhập -> giờ của các lần gửi file trong một phút gần nhất. Chỉ đụng tới khi giữ Database.LOCK. */
    private static final Map<String, Deque<Long>> recentUploads = new HashMap<>();

    private MediaService() {}

    /** Gọi khi bật server (test bật nhiều server liên tiếp), để lượt gửi của server cũ không tính sang. */
    public static void reset() {
        synchronized (Database.LOCK) {
            recentUploads.clear();
        }
    }

    public static Map<String, Object> upload(User user, String sessionId, String mime, long size, String cid,
                                             InputStream body) throws IOException {
        // Bước 1
        String kind;
        synchronized (Database.LOCK) {
            Session session = findSessionToSend(user, sessionId);
            if (cid != null && session.cids.contains(cid)) {
                // Trình duyệt gửi lại sau khi rớt mạng mà lần trước đã tới nơi: không thêm tin thứ hai
                return Json.obj("ok", true, "duplicate", true);
            }
            kind = MediaRules.kindOf(mime);
            MediaRules.checkSize(kind, size);
            checkRate(user.id);
        }

        // Bước 2
        Path temp = MediaModel.receive(body, size);
        if (temp == null) {
            throw new AppError(Errors.FILE_INCOMPLETE);
        }
        String realMime;
        try {
            byte[] head = MediaModel.readHead(temp, MediaRules.HEAD_BYTES);
            realMime = MediaRules.checkContent(head, kind);
        } catch (AppError | IOException e) {
            MediaModel.discard(temp);
            throw e;
        }

        // Bước 3
        synchronized (Database.LOCK) {
            Session session;
            try {
                session = findSessionToSend(user, sessionId);
            } catch (AppError e) {
                MediaModel.discard(temp);
                throw e;
            }
            MediaFile file = newFile(user, session, kind, realMime, size);
            MediaModel.keep(temp, file);
            long messageId = ChatService.sendAttachment(user, session, attachmentOf(file), cid);
            return Json.obj("ok", true, "fileId", file.id, "messageId", messageId);
        }
    }

    /**
     * Tìm file để xem. File không có và file không được phép xem đều báo cùng một câu,
     * để người ngoài không dò được mã nào là file có thật.
     */
    public static MediaFile open(User user, String fileId) {
        synchronized (Database.LOCK) {
            MediaFile file = null;
            if (fileId != null) {
                file = MediaModel.findById(fileId);
            }
            if (file == null) {
                throw new AppError(Errors.FILE_NOT_FOUND, HttpStatus.NOT_FOUND);
            }
            Session session = SessionModel.findById(file.sessionId);
            if (session == null || !canView(user, session)) {
                throw new AppError(Errors.FILE_NOT_FOUND, HttpStatus.NOT_FOUND);
            }
            return file;
        }
    }

    public static Path pathOf(MediaFile file) {
        return MediaModel.fileOf(file.id);
    }

    /** Ai xem được file của một phiên: khách chủ phiên, nhân viên đang phụ trách, và quản lý. */
    static boolean canView(User user, Session session) {
        if (user.role == Role.MANAGER) {
            return true;
        }
        if (user.role == Role.CUSTOMER) {
            return user.id.equals(session.customer);
        }
        return user.id.equals(session.agent);
    }

    /** Cùng quy tắc với gửi tin chữ: khách chỉ phiên của mình, nhân viên chỉ phiên mình đang phụ trách. */
    private static Session findSessionToSend(User user, String sessionId) {
        Session session;
        try {
            session = SessionService.findForUser(user, sessionId);
        } catch (AppError e) {
            throw new AppError(e.getMessage(), HttpStatus.FORBIDDEN);
        }
        if (session.status == SessionStatus.ENDED) {
            throw new AppError(Errors.SESSION_ENDED, HttpStatus.FORBIDDEN);
        }
        return session;
    }

    /** Mỗi người tối đa Config.uploadsPerMinute file trong một phút. */
    private static void checkRate(String username) {
        long now = System.currentTimeMillis();
        Deque<Long> times = recentUploads.computeIfAbsent(username, key -> new ArrayDeque<>());
        while (!times.isEmpty() && now - times.peekFirst() > MINUTE) {
            times.pollFirst();
        }
        if (times.size() >= Config.uploadsPerMinute) {
            throw new AppError(Errors.UPLOAD_TOO_FAST, HttpStatus.TOO_MANY_REQUESTS);
        }
        times.addLast(now);
    }

    private static MediaFile newFile(User user, Session session, String kind, String mime, long size) {
        MediaFile file = new MediaFile();
        file.id = TokenUtil.newToken();
        file.sessionId = session.id;
        file.kind = kind;
        file.mime = mime;
        file.size = size;
        file.uploader = user.id;
        file.createdAt = System.currentTimeMillis();
        return file;
    }

    /** Phần gắn vào tin nhắn: đủ để giao diện biết vẽ ảnh hay video và tải từ đâu. */
    private static Map<String, Object> attachmentOf(MediaFile file) {
        Map<String, Object> attachment = new LinkedHashMap<>();
        attachment.put("id", file.id);
        attachment.put("kind", file.kind);
        attachment.put("mime", file.mime);
        attachment.put("size", file.size);
        return attachment;
    }
}
