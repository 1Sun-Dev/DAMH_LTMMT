package services;

import entities.Faq;
import entities.Session;
import entities.SessionStatus;
import models.FaqModel;
import utils.Json;
import java.util.Map;

/**
 * Trợ lý tự động: khách nhắn lúc đang chờ thì trả lời theo câu hỏi thường gặp, nếu khớp.
 * Nhân viên đã nhận khách thì bot im, để khách không bị hai bên cùng trả lời.
 */
public final class BotService {
    public static final String NAME = "Trợ lý tự động";
    private static final String FOOTER = "\n\n(Trả lời tự động. Bạn vẫn giữ chỗ trong hàng đợi, nhân viên sẽ vào ngay khi rảnh.)";

    private BotService() {}

    public static void replyIfWaiting(Session session, String customerText) {
        if (session.status != SessionStatus.WAITING) {
            return;
        }
        Faq faq = FaqMatcher.best(FaqModel.findAll(), customerText);
        if (faq == null || alreadyAnswered(session, faq)) {
            return;
        }
        ChatService.addBotMessage(session, faq.answer + FOOTER, faq.id);
    }

    /** Mỗi câu chỉ trả lời một lần trong một phiên, khách hỏi lại thì thôi (tránh lặp như máy). */
    private static boolean alreadyAnswered(Session session, Faq faq) {
        for (Map<String, Object> message : session.messages) {
            if (faq.id.equals(Json.str(message, "faq"))) {
                return true;
            }
        }
        return false;
    }
}
