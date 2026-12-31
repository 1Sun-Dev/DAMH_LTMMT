package services;

import configs.Config;
import constants.AppError;
import constants.Errors;
import entities.Faq;
import entities.User;
import models.FaqModel;

/** Quản lý soạn câu hỏi thường gặp cho bot. */
public final class FaqService {
    private FaqService() {}

    /** id là null thì thêm câu mới, có id thì sửa câu đó. */
    public static void save(User user, String id, String keywords, String answer) {
        if (id == null) {
            create(keywords, answer);
            AuditService.write(user, "Thêm câu hỏi thường gặp: " + keywords);
        } else {
            Faq faq = find(id);
            faq.keywords = keywords;
            faq.answer = answer;
            AuditService.write(user, "Sửa câu hỏi thường gặp: " + keywords);
        }
        FaqModel.save();
        NotifyService.allFaqs();
    }

    public static void remove(User user, String id) {
        Faq faq = find(id);
        FaqModel.remove(id);
        FaqModel.save();
        AuditService.write(user, "Xóa câu hỏi thường gặp: " + faq.keywords);
        NotifyService.allFaqs();
    }

    private static void create(String keywords, String answer) {
        if (FaqModel.findAll().size() >= Config.maxFaqs) {
            throw new AppError(Errors.TOO_MANY_FAQS);
        }
        FaqModel.create(keywords, answer);
    }

    private static Faq find(String id) {
        Faq faq = FaqModel.findById(id);
        if (faq == null) {
            throw new AppError(Errors.FAQ_NOT_FOUND);
        }
        return faq;
    }
}
