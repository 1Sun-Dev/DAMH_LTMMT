package services;

import constants.AppError;
import constants.Errors;
import entities.Agent;
import entities.Customer;
import entities.Role;
import entities.Session;
import entities.SessionStatus;
import entities.User;
import models.AgentModel;
import models.CustomerModel;
import models.SessionModel;
import java.util.LinkedHashMap;
import java.util.Map;

/** Gửi tin nhắn và báo "đang gõ". */
public final class ChatService {
    private ChatService() {}

    public static void sendMessage(User user, Session session, String text, String cid, long replyTo) {
        if (session.status == SessionStatus.ENDED) {
            throw new AppError(Errors.SESSION_ENDED);
        }
        // Client gửi lại tin cũ sau khi rớt mạng: đã có rồi thì bỏ qua
        if (session.cids.contains(cid)) {
            return;
        }

        // Tin gốc vừa bị thu hồi thì vẫn gửi, chỉ bỏ phần trích: chặn lại là khách mất câu vừa gõ
        if (MessageService.findChatMessage(session, replyTo) == null) {
            replyTo = 0;
        }
        addFromUser(user, session, text, cid, null, replyTo);
        if (user.role == Role.CUSTOMER) {
            BotService.replyIfWaiting(session, text); // đang chờ mà hỏi câu thường gặp thì bot trả lời ngay
        }
    }

    /**
     * Tin nhắn kèm ảnh/video. File đã được MediaService kiểm tra và cất xong; ở đây chỉ thêm tin.
     * Nội dung chữ để trống, giao diện nhìn trường attachment để vẽ ảnh hay video. Trả về mã tin.
     */
    public static long sendAttachment(User user, Session session, Map<String, Object> attachment, String cid) {
        addFromUser(user, session, "", cid, attachment, 0);
        return session.lastMessageId;
    }

    /** Khách gửi thì gia hạn token; nhân viên gửi thì ghi lúc hoạt động gần nhất (để chia khách công bằng). */
    private static void addFromUser(User user, Session session, String text, String cid,
                                    Map<String, Object> attachment, long replyTo) {
        if (user.role == Role.CUSTOMER) {
            Customer customer = CustomerModel.findByUsername(user.id);
            CustomerTokenService.renew(customer);
            addMessage(session, "customer", customer.name, text, cid, attachment, replyTo);
        } else {
            Agent agent = AgentModel.findByUsername(user.id);
            agent.lastActiveAt = System.currentTimeMillis();
            boolean wasOverdue = ReminderService.isOverdue(session);
            addMessage(session, "agent", agent.name, text, cid, attachment, replyTo);
            if (wasOverdue) {
                NotifyService.activeChats(); // đã trả lời: quản lý thôi thấy cuộc này màu đỏ
            }
        }
    }

    public static void typing(User user, Session session, boolean typing) {
        if (user.role == Role.CUSTOMER) {
            NotifyService.customerTyping(session, typing);
        } else {
            NotifyService.agentTyping(session, typing);
        }
    }

    /**
     * Quản lý nhắn riêng cho nhân viên trong một cuộc chat. Chỉ nhân viên phụ trách và quản lý nhận được,
     * khách không nhận và cũng không thấy khi tải lại. Không tính là "có tin mới" để cuộc chat khỏi bị coi là còn sôi nổi.
     */
    public static void addInternalMessage(Agent manager, Session session, String text, String cid) {
        if (session.cids.contains(cid)) {
            return;
        }
        session.lastMessageId = session.lastMessageId + 1;

        Map<String, Object> message = new LinkedHashMap<>();
        message.put("id", session.lastMessageId);
        message.put("from", "manager");
        message.put("name", manager.name);
        message.put("text", text);
        message.put("ts", System.currentTimeMillis());
        message.put("cid", cid);
        message.put("internal", true);

        session.internalMessages.add(message);
        if (cid != null) {
            session.cids.add(cid);
        }
        SessionModel.save();
        NotifyService.internalMessage(session, message);
    }

    /** Câu trả lời tự động của bot. Ghi lại mã câu hỏi (faq) để mỗi câu chỉ trả lời một lần trong một phiên. */
    public static void addBotMessage(Session session, String text, String faqId) {
        addMessage(session, "bot", BotService.NAME, text, null, null, 0);
        Map<String, Object> message = session.messages.get(session.messages.size() - 1);
        message.put("faq", faqId);
        SessionModel.save();
    }

    public static void addSystemMessage(Session session, String text) {
        addMessage(session, "system", "Hệ thống", text, null, null, 0);
    }

    /** Vấn đề khách nhập ở form là câu đầu tiên khách nói, nên hiện như một tin nhắn của khách. */
    public static void addIssueMessage(Session session) {
        addMessage(session, "customer", session.customerName, session.issue, null, null, 0);
    }

    /** Thêm tin vào lịch sử, lưu xuống file, rồi gửi cho cả hai phía. */
    private static void addMessage(Session session, String from, String name, String text, String cid,
                                   Map<String, Object> attachment, long replyTo) {
        session.lastMessageId = session.lastMessageId + 1;

        Map<String, Object> message = new LinkedHashMap<>();
        message.put("id", session.lastMessageId);
        message.put("from", from);
        message.put("name", name);
        message.put("text", text);
        message.put("ts", System.currentTimeMillis());
        message.put("cid", cid);
        if (attachment != null) {
            message.put("attachment", attachment); // tin chữ thường không có trường này, giữ đúng định dạng cũ
        }
        if (replyTo != 0) {
            message.put("replyTo", replyTo); // chỉ lưu mã tin gốc: tin gốc bị thu hồi thì phần trích cũng hết theo
        }

        session.messages.add(message);
        session.lastMessageAt = System.currentTimeMillis();
        if (cid != null) {
            session.cids.add(cid);
        }
        SessionModel.save();
        NotifyService.message(session, message);
    }
}
