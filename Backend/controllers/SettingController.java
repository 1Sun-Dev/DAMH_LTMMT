package controllers;

import constants.Errors;
import constants.Limits;
import entities.WorkHours;
import express.Request;
import express.Response;
import services.BlockService;
import services.DepartmentService;
import services.HoursService;
import services.FaqService;
import services.TemplateService;
import services.ViewService;

/**
 * Mục Cài đặt của quản lý: phòng ban, giờ làm việc, câu mẫu, khách bị chặn.
 * Lưu xong thì trả "saved" kèm kind, để giao diện biết form nào đã xong mà đóng lại.
 */
public final class SettingController {
    private SettingController() {}

    // ----- Phòng ban -----

    public static void createDepartment(Request req, Response res) {
        String name = Input.line(req, "name", Limits.DEPARTMENT, Errors.DEPARTMENT_NAME_INVALID);
        DepartmentService.create(req.user, name);
        res.send("saved", "kind", "department", "message", "Đã thêm phòng " + name + ".");
    }

    public static void renameDepartment(Request req, Response res) {
        String id = Input.id(req, "id");
        String name = Input.line(req, "name", Limits.DEPARTMENT, Errors.DEPARTMENT_NAME_INVALID);
        DepartmentService.rename(req.user, id, name);
        res.send("saved", "kind", "department", "message", "Đã đổi tên phòng.");
    }

    public static void hideDepartment(Request req, Response res) {
        String id = Input.id(req, "id");
        boolean hidden = req.bool("hidden");
        DepartmentService.setHidden(req.user, id, hidden);
        String message = hidden ? "Đã ẩn phòng, khách mới không thấy nữa." : "Đã hiện lại phòng.";
        res.send("saved", "kind", "department", "message", message);
    }

    // ----- Giờ làm việc -----

    public static void saveHours(Request req, Response res) {
        WorkHours hours = new WorkHours();
        hours.enabled = req.bool("enabled");
        hours.days = Input.days(req, "days");
        hours.open = Input.time(req, "open");
        hours.close = Input.time(req, "close");
        HoursService.save(req.user, hours);
        res.send("saved", "kind", "hours", "message", "Đã lưu giờ làm việc.");
    }

    // ----- Câu trả lời mẫu -----

    public static void saveTemplate(Request req, Response res) {
        String id = Input.id(req, "id");
        String title = Input.line(req, "title", Limits.TEMPLATE_TITLE, Errors.TEMPLATE_INVALID);
        String text = Input.paragraph(req, "text", Limits.TEMPLATE_TEXT, Errors.TEMPLATE_INVALID);
        TemplateService.save(req.user, id, title, text);
        res.send("saved", "kind", "template", "message", "Đã lưu câu mẫu.");
    }

    /** Không có id là thêm câu mới. keywords = các cụm từ khóa cách nhau bằng dấu phẩy. */
    public static void saveFaq(Request req, Response res) {
        String id = Input.id(req, "id");
        String keywords = Input.line(req, "keywords", Limits.FAQ_KEYWORDS, Errors.FAQ_KEYWORDS_INVALID);
        String answer = Input.paragraph(req, "answer", Limits.FAQ_ANSWER, Errors.FAQ_ANSWER_INVALID);
        FaqService.save(req.user, id, keywords, answer);
        res.send("saved", "kind", "faq", "message", "Đã lưu câu hỏi thường gặp.");
    }

    public static void removeFaq(Request req, Response res) {
        String id = Input.id(req, "id");
        FaqService.remove(req.user, id);
        res.send("saved", "kind", "faq", "message", "Đã xóa câu hỏi thường gặp.");
    }

    public static void removeTemplate(Request req, Response res) {
        String id = Input.id(req, "id");
        TemplateService.remove(req.user, id);
        res.send("saved", "kind", "template", "message", "Đã xóa câu mẫu.");
    }

    // ----- Khách bị chặn -----

    public static void blockCustomer(Request req, Response res) {
        String username = Input.username(req, "username");
        String reason = Input.line(req, "reason", Limits.BLOCK_REASON, Errors.BLOCK_REASON_INVALID);
        BlockService.block(req.user, username, reason);
        sendBlocked(res);
        res.send("saved", "kind", "customer", "message", "Đã chặn khách " + username + ".");
    }

    public static void unblockCustomer(Request req, Response res) {
        String username = Input.username(req, "username");
        BlockService.unblock(req.user, username);
        sendBlocked(res);
        res.send("saved", "kind", "customer", "message", "Đã bỏ chặn khách " + username + ".");
    }

    public static void blockedCustomers(Request req, Response res) {
        sendBlocked(res);
    }

    private static void sendBlocked(Response res) {
        res.send("blocked_customers", "items", ViewService.blockedCustomers(BlockService.findBlocked()));
    }
}
