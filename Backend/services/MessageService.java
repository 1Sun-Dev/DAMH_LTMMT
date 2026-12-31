package services;

import configs.Config;
import constants.AppError;
import constants.Errors;
import constants.Reactions;
import entities.Role;
import entities.Session;
import entities.SessionStatus;
import entities.User;
import models.MediaModel;
import models.SessionModel;
import utils.Json;
import java.util.LinkedHashMap;
import java.util.Map;

/** Thao tác trên một tin đã gửi: thả cảm xúc, thu hồi, ghim. */
public final class MessageService {
    private static final String SYSTEM = "system";

    private MessageService() {}

    /** Mỗi phía thả một cảm xúc cho mỗi tin. Gửi tên khác là đổi, không gửi tên là bỏ. */
    public static void react(User user, Session session, long messageId, String reaction) {
        Map<String, Object> message = findUsable(session, messageId);
        if (reaction != null && !Reactions.isValid(reaction)) {
            throw new AppError(Errors.REACTION_INVALID);
        }

        // Tạo Map mới thay vì sửa Map cũ, để tin cũ đọc từ file hay chưa ai thả đều xử lý như nhau
        Map<String, Object> reactions = new LinkedHashMap<>();
        if (message.get("reactions") != null) {
            reactions.putAll(Json.asObject(message.get("reactions")));
        }
        if (reaction == null) {
            reactions.remove(sideOf(user));
        } else {
            reactions.put(sideOf(user), reaction);
        }
        message.put("reactions", reactions);

        SessionModel.save();
        NotifyService.messageChanged(session, message);
    }

    /** Xóa hẳn nội dung ở server, không chỉ giấu trên màn hình, nên quản lý và file db.json cũng không còn. */
    public static void recall(User user, Session session, long messageId) {
        Map<String, Object> message = findUsable(session, messageId);
        checkCanRecall(user, session, message);
        wipe(session, message);
    }

    /**
     * Quản lý gỡ tin vi phạm của bất kỳ ai (khách, nhân viên, bot), kể cả ở cuộc đã kết thúc.
     * Xóa nội dung như thu hồi, nhưng ghi removedBy để hai bên thấy "đã bị quản lý gỡ" chứ không phải người gửi tự thu hồi.
     */
    public static void removeByManager(User user, Session session, long messageId) {
        Map<String, Object> message = findChatMessage(session, messageId);
        if (message == null) {
            throw new AppError(Errors.MESSAGE_NOT_FOUND);
        }
        String sender = Json.str(message, "name");
        message.put("removedBy", "manager");
        wipe(session, message);
        AuditService.write(user, "Gỡ tin nhắn của " + sender + " trong cuộc chat của khách " + session.customerName);
    }

    /** Bỏ chữ, ảnh, cảm xúc, phần trích; tin vẫn giữ chỗ trong cuộc chat để thứ tự không bị xô lệch. */
    private static void wipe(Session session, Map<String, Object> message) {
        long messageId = Json.num(message, "id", 0);
        removeFile(message);
        message.put("text", "");
        message.remove("attachment");
        message.remove("reactions");
        message.remove("replyTo");
        message.put("recalled", true);
        SessionModel.save();
        NotifyService.messageChanged(session, message);

        if (session.pinnedId == messageId) {
            setPinned(session, 0);
        }
    }

    /** Mỗi cuộc chat ghim một tin, ghim tin khác thì thay tin cũ. messageId = 0 là bỏ ghim. */
    public static void pin(Session session, long messageId) {
        checkOpen(session);
        if (messageId != 0) {
            findUsable(session, messageId);
        }
        setPinned(session, messageId);
    }

    /** Tin có thể trả lời, thả cảm xúc, ghim. Không có, là dòng hệ thống hoặc đã thu hồi thì trả null. */
    static Map<String, Object> findChatMessage(Session session, long messageId) {
        for (Map<String, Object> message : session.messages) {
            if (Json.num(message, "id", 0) != messageId) {
                continue;
            }
            boolean system = SYSTEM.equals(message.get("from"));
            boolean recalled = Json.bool(message, "recalled");
            if (system || recalled) {
                return null;
            }
            return message;
        }
        return null;
    }

    private static Map<String, Object> findUsable(Session session, long messageId) {
        checkOpen(session);
        Map<String, Object> message = findChatMessage(session, messageId);
        if (message == null) {
            throw new AppError(Errors.MESSAGE_NOT_FOUND);
        }
        return message;
    }

    private static void checkOpen(Session session) {
        if (session.status == SessionStatus.ENDED) {
            throw new AppError(Errors.SESSION_ENDED);
        }
    }

    private static void checkCanRecall(User user, Session session, Map<String, Object> message) {
        if (!sideOf(user).equals(message.get("from"))) {
            throw new AppError(Errors.NOT_YOUR_MESSAGE);
        }
        // Câu mở đầu còn nằm ở tiêu đề cuộc chat và hàng đợi, thu hồi mỗi tin nhắn thì vẫn lộ. Câu này không có cid
        if (message.get("cid") == null) {
            throw new AppError(Errors.CANNOT_RECALL_ISSUE);
        }
        // Tin đã cũ: người kia có thể đã đọc và làm theo, thu hồi lúc này dễ gây hiểu lầm
        long ageMs = System.currentTimeMillis() - Json.num(message, "ts", 0);
        if (ageMs > Config.recallLimitMs) {
            throw new AppError(Errors.RECALL_TOO_LATE);
        }
        // Khách vừa được chuyển sang: tin trước đó là của nhân viên cũ, không phải của mình
        boolean beforeMe = Json.num(message, "id", 0) <= session.agentSince;
        if (user.role != Role.CUSTOMER && beforeMe) {
            throw new AppError(Errors.NOT_YOUR_MESSAGE);
        }
    }

    private static void removeFile(Map<String, Object> message) {
        if (message.get("attachment") == null) {
            return;
        }
        Map<String, Object> attachment = Json.asObject(message.get("attachment"));
        String fileId = Json.str(attachment, "id");
        MediaModel.remove(fileId);
    }

    private static void setPinned(Session session, long messageId) {
        session.pinnedId = messageId;
        SessionModel.save();
        NotifyService.pinned(session);
    }

    /** Trùng với giá trị trường from của tin nhắn. */
    private static String sideOf(User user) {
        if (user.role == Role.CUSTOMER) {
            return "customer";
        }
        return "agent";
    }
}
