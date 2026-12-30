package services;

import configs.Config;
import constants.AppError;
import constants.Errors;
import entities.Template;
import entities.User;
import models.TemplateModel;

/** Quản lý soạn câu trả lời mẫu. Lưu xong thì mọi nhân viên đang mở màn thấy ngay. */
public final class TemplateService {
    private TemplateService() {}

    /** id là null thì thêm câu mới, có id thì sửa câu đó. */
    public static void save(User user, String id, String title, String text) {
        if (id == null) {
            create(title, text);
            AuditService.write(user, "Thêm câu mẫu " + title);
        } else {
            Template template = find(id);
            template.title = title;
            template.text = text;
            AuditService.write(user, "Sửa câu mẫu " + title);
        }
        TemplateModel.save();
        NotifyService.allTemplates();
    }

    public static void remove(User user, String id) {
        Template template = find(id);
        TemplateModel.remove(id);
        TemplateModel.save();
        AuditService.write(user, "Xóa câu mẫu " + template.title);
        NotifyService.allTemplates();
    }

    private static void create(String title, String text) {
        if (TemplateModel.findAll().size() >= Config.maxTemplates) {
            throw new AppError(Errors.TOO_MANY_TEMPLATES);
        }
        TemplateModel.create(title, text);
    }

    private static Template find(String id) {
        Template template = TemplateModel.findById(id);
        if (template == null) {
            throw new AppError(Errors.TEMPLATE_NOT_FOUND);
        }
        return template;
    }
}
