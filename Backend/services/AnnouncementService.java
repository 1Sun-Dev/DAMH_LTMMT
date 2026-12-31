package services;

import configs.Config;
import constants.AppError;
import constants.Errors;
import entities.Agent;
import entities.Announcement;
import entities.Department;
import entities.Role;
import entities.User;
import models.AgentModel;
import models.AnnouncementModel;
import models.DepartmentModel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Quản lý gửi thông báo cho nhân viên; nhân viên bấm "Đã đọc"; quản lý biết ai đã đọc. */
public final class AnnouncementService {
    public static final String TO_ALL = "all";
    public static final String TO_DEPARTMENT = "department";
    public static final String TO_AGENT = "agent";

    private AnnouncementService() {}

    /** target = all | department | agent; targetId = mã phòng hoặc tên đăng nhập (all thì bỏ trống). */
    public static void send(User user, String target, String targetId, String text) {
        List<String> recipients = findRecipients(target, targetId);
        if (recipients.isEmpty()) {
            throw new AppError(Errors.ANNOUNCEMENT_NO_ONE);
        }
        Agent manager = AgentModel.findByUsername(user.id);
        String label = labelOf(target, targetId);
        AnnouncementModel.create(manager.username, manager.name, label, text, recipients);
        AnnouncementModel.save();
        AuditService.write(user, "Gửi thông báo cho " + label);

        for (String username : recipients) {
            NotifyService.announcements(AgentModel.findByUsername(username));
        }
        NotifyService.sentAnnouncements();
    }

    /** Chỉ người nhận mới đánh dấu được; bấm lần hai thì thôi. */
    public static void markRead(User user, String id) {
        Announcement announcement = AnnouncementModel.findById(id);
        if (announcement == null || !announcement.recipients.contains(user.id)) {
            throw new AppError(Errors.ANNOUNCEMENT_NOT_FOUND);
        }
        if (announcement.readBy.contains(user.id)) {
            return;
        }
        announcement.readBy.add(user.id);
        AnnouncementModel.save();
        NotifyService.announcements(AgentModel.findByUsername(user.id));
        NotifyService.sentAnnouncements();
    }

    /** Thông báo của một nhân viên, mới trước, kèm đã đọc hay chưa. */
    public static List<Object> forAgent(Agent agent) {
        List<Object> rows = new ArrayList<>();
        for (Announcement announcement : AnnouncementModel.findLatest(Integer.MAX_VALUE)) {
            if (rows.size() >= Config.maxAnnouncementsShown) {
                break;
            }
            if (!announcement.recipients.contains(agent.username)) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", announcement.id);
            row.put("fromName", announcement.fromName);
            row.put("text", announcement.text);
            row.put("ts", announcement.ts);
            row.put("read", announcement.readBy.contains(agent.username));
            rows.add(row);
        }
        return rows;
    }

    /** Cho quản lý: các thông báo gần nhất, mỗi cái ai đã đọc, ai chưa. */
    public static List<Object> forManager() {
        List<Object> rows = new ArrayList<>();
        for (Announcement announcement : AnnouncementModel.findLatest(Config.maxAnnouncementsShown)) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", announcement.id);
            row.put("fromName", announcement.fromName);
            row.put("targetLabel", announcement.targetLabel);
            row.put("text", announcement.text);
            row.put("ts", announcement.ts);
            row.put("total", announcement.recipients.size());
            row.put("readNames", namesOf(announcement.readBy));
            row.put("unreadNames", namesOf(unread(announcement)));
            rows.add(row);
        }
        return rows;
    }

    /** Chỉ nhân viên đang dùng được (không tính quản lý, không tính người bị khóa). */
    private static List<String> findRecipients(String target, String targetId) {
        List<String> recipients = new ArrayList<>();
        for (Agent agent : AgentModel.findAll()) {
            if (agent.role != Role.AGENT || agent.disabled) {
                continue;
            }
            if (matches(agent, target, targetId)) {
                recipients.add(agent.username);
            }
        }
        return recipients;
    }

    private static boolean matches(Agent agent, String target, String targetId) {
        if (TO_ALL.equals(target)) {
            return true;
        }
        if (TO_DEPARTMENT.equals(target)) {
            return agent.department.equals(targetId);
        }
        if (TO_AGENT.equals(target)) {
            return agent.username.equals(targetId);
        }
        throw new AppError(Errors.ANNOUNCEMENT_TARGET_INVALID);
    }

    private static String labelOf(String target, String targetId) {
        if (TO_DEPARTMENT.equals(target)) {
            Department department = DepartmentModel.findById(targetId);
            return "Phòng " + department.name;
        }
        if (TO_AGENT.equals(target)) {
            return AgentModel.findByUsername(targetId).name;
        }
        return "Tất cả nhân viên";
    }

    private static List<String> unread(Announcement announcement) {
        List<String> unread = new ArrayList<>();
        for (String username : announcement.recipients) {
            if (!announcement.readBy.contains(username)) {
                unread.add(username);
            }
        }
        return unread;
    }

    /** Tên đăng nhập -> họ tên hiện tại. Tài khoản đã bị xóa khỏi file thì giữ tên đăng nhập. */
    private static List<String> namesOf(List<String> usernames) {
        List<String> names = new ArrayList<>();
        for (String username : usernames) {
            Agent agent = AgentModel.findByUsername(username);
            names.add(agent == null ? username : agent.name);
        }
        return names;
    }
}
