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

    public static void sendMessage(User user, Session session, String text, String cid) {
        if (session.status == SessionStatus.ENDED) {
            throw new AppError(Errors.SESSION_ENDED);
        }
        // Client gửi lại tin cũ sau khi rớt mạng: đã có rồi thì bỏ qua
        if (session.cids.contains(cid)) {
            return;
        }

        addFromUser(user, session, text, cid, null);
    }

    /**
     * Tin nhắn kèm ảnh/video. File đã được MediaService kiểm tra và cất xong; ở đây chỉ thêm tin.
     * Nội dung chữ để trống, giao diện nhìn trường attachment để vẽ ảnh hay video. Trả về mã tin.
     */
    public static long sendAttachment(User user, Session session, Map<String, Object> attachment, String cid) {
        addFromUser(user, session, "", cid, attachment);
        return session.lastMessageId;
    }

    /** Khách gửi thì gia hạn token; nhân viên gửi thì ghi lúc hoạt động gần nhất (để chia khách công bằng). */
    private static void addFromUser(User user, Session session, String text, String cid, Map<String, Object> attachment) {
        if (user.role == Role.CUSTOMER) {
            Customer customer = CustomerModel.findByUsername(user.id);
            CustomerTokenService.renew(customer);
            addMessage(session, "customer", customer.name, text, cid, attachment);
        } else {
            Agent agent = AgentModel.findByUsername(user.id);
            agent.lastActiveAt = System.currentTimeMillis();
            addMessage(session, "agent", agent.name, text, cid, attachment);
        }
    }

    public static void typing(User user, Session session, boolean typing) {
        if (user.role == Role.CUSTOMER) {
            NotifyService.customerTyping(session, typing);
        } else {
            NotifyService.agentTyping(session, typing);
        }
    }

    public static void addSystemMessage(Session session, String text) {
        addMessage(session, "system", "Hệ thống", text, null, null);
    }

    /** Vấn đề khách nhập ở form là câu đầu tiên khách nói, nên hiện như một tin nhắn của khách. */
    public static void addIssueMessage(Session session) {
        addMessage(session, "customer", session.customerName, session.issue, null, null);
    }

    /** Thêm tin vào lịch sử, lưu xuống file, rồi gửi cho cả hai phía. */
    private static void addMessage(Session session, String from, String name, String text, String cid,
                                   Map<String, Object> attachment) {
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

        session.messages.add(message);
        session.lastMessageAt = System.currentTimeMillis();
        if (cid != null) {
            session.cids.add(cid);
        }
        SessionModel.save();
        NotifyService.message(session, message);
    }
}
