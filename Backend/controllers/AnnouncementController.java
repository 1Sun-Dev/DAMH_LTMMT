package controllers;

import constants.Errors;
import constants.Limits;
import express.Request;
import express.Response;
import services.AnnouncementService;

/** Thông báo của quản lý cho nhân viên. */
public final class AnnouncementController {
    private AnnouncementController() {}

    /** target = all | department | agent; targetId = mã phòng hoặc tên đăng nhập nhân viên. */
    public static void send(Request req, Response res) {
        String target = Input.announcementTarget(req, "target");
        String targetId = Input.id(req, "targetId");
        String text = Input.paragraph(req, "text", Limits.ANNOUNCEMENT, Errors.ANNOUNCEMENT_INVALID);
        AnnouncementService.send(req.user, target, targetId, text);
        res.send("saved", "kind", "announcement", "message", "Đã gửi thông báo.");
    }

    public static void markRead(Request req, Response res) {
        String id = Input.id(req, "id");
        AnnouncementService.markRead(req.user, id);
    }
}
