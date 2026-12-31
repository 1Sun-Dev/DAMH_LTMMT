package services;

import configs.Config;
import entities.Agent;
import entities.Session;
import entities.SessionStatus;
import models.AgentModel;
import models.SessionModel;
import utils.Json;
import java.util.List;
import java.util.Map;

/**
 * Nhắc khi nhân viên bỏ quên khách: khách nhắn mà chưa ai trả lời.
 * Quá Config.replyRemindMs thì nhắc nhân viên, quá Config.replyEscalateMs thì báo quản lý.
 * Mỗi tin của khách chỉ nhắc một lần ở mỗi mức (nhớ mã tin đã nhắc), để không nhắc liên tục mỗi giây.
 */
public final class ReminderService {
    private ReminderService() {}

    /** Gọi mỗi giây từ jobs/ReplyReminderJob. */
    public static void check(Session session) {
        Map<String, Object> waiting = unansweredMessage(session);
        if (waiting == null) {
            return;
        }
        long messageId = Json.num(waiting, "id", 0);
        long waitedMs = System.currentTimeMillis() - Json.num(waiting, "ts", 0);

        if (waitedMs > Config.replyRemindMs && session.remindedFor < messageId) {
            session.remindedFor = messageId;
            session.reminders = session.reminders + 1;
            SessionModel.save();
            NotifyService.replyReminder(session, minutesOf(waitedMs));
        }
        if (waitedMs > Config.replyEscalateMs && session.escalatedFor < messageId) {
            session.escalatedFor = messageId;
            Agent agent = AgentModel.findByUsername(session.agent);
            NotifyService.replyOverdue(session, agent.name, minutesOf(waitedMs));
            NotifyService.activeChats(); // danh sách của quản lý tô đỏ cuộc chat này
        }
    }

    /** Đã báo quản lý và khách vẫn chưa được trả lời: quản lý thấy cuộc này màu đỏ. */
    public static boolean isOverdue(Session session) {
        Map<String, Object> waiting = unansweredMessage(session);
        if (waiting == null) {
            return false;
        }
        return session.escalatedFor == Json.num(waiting, "id", 0);
    }

    /**
     * Tin khách đang chờ trả lời: tin cuối cùng (bỏ dòng hệ thống, tin đã thu hồi) mà là của khách.
     * Cuộc chat chưa có người nhận, hay tin cuối là của nhân viên, thì không có gì phải nhắc.
     */
    private static Map<String, Object> unansweredMessage(Session session) {
        if (session.status != SessionStatus.ACTIVE) {
            return null;
        }
        List<Map<String, Object>> messages = session.messages;
        for (int index = messages.size() - 1; index >= 0; index--) {
            Map<String, Object> message = messages.get(index);
            String from = Json.str(message, "from");
            // Câu của bot không phải câu trả lời của nhân viên, nên bỏ qua như dòng hệ thống
            boolean skip = "system".equals(from) || "bot".equals(from) || Json.bool(message, "recalled");
            if (skip) {
                continue;
            }
            if ("customer".equals(from)) {
                return message;
            }
            return null;
        }
        return null;
    }

    private static long minutesOf(long ms) {
        return ms / 60_000;
    }
}
