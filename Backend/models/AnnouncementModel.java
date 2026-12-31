package models;

import entities.Announcement;
import utils.Json;
import utils.TokenUtil;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bảng announcements trong db.json: thông báo của quản lý cho nhân viên, cũ trước mới sau. */
public final class AnnouncementModel {
    private static final List<Announcement> announcements = new ArrayList<>();

    private AnnouncementModel() {}

    public static Announcement create(String from, String fromName, String targetLabel, String text, List<String> recipients) {
        Announcement announcement = new Announcement();
        announcement.id = TokenUtil.newId();
        announcement.from = from;
        announcement.fromName = fromName;
        announcement.targetLabel = targetLabel;
        announcement.text = text;
        announcement.ts = System.currentTimeMillis();
        announcement.recipients.addAll(recipients);
        announcements.add(announcement);
        return announcement;
    }

    public static Announcement findById(String id) {
        for (Announcement announcement : announcements) {
            if (announcement.id.equals(id)) {
                return announcement;
            }
        }
        return null;
    }

    /** limit thông báo gần nhất, mới trước. */
    public static List<Announcement> findLatest(int limit) {
        List<Announcement> latest = new ArrayList<>();
        for (int index = announcements.size() - 1; index >= 0; index--) {
            if (latest.size() >= limit) {
                break;
            }
            latest.add(announcements.get(index));
        }
        return latest;
    }

    public static void save() {
        Database.save();
    }

    /** Bảng chưa có (db.json bản cũ) thì là null. */
    static void load(Object rows) {
        announcements.clear();
        if (rows == null) {
            return;
        }
        for (Map<String, Object> row : Json.rows(rows)) {
            announcements.add(fromJson(row));
        }
    }

    static List<Object> toJson() {
        List<Object> rows = new ArrayList<>();
        for (Announcement announcement : announcements) {
            rows.add(toJson(announcement));
        }
        return rows;
    }

    private static Map<String, Object> toJson(Announcement announcement) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", announcement.id);
        row.put("from", announcement.from);
        row.put("fromName", announcement.fromName);
        row.put("targetLabel", announcement.targetLabel);
        row.put("text", announcement.text);
        row.put("ts", announcement.ts);
        row.put("recipients", announcement.recipients);
        row.put("readBy", announcement.readBy);
        return row;
    }

    private static Announcement fromJson(Map<String, Object> row) {
        Announcement announcement = new Announcement();
        announcement.id = Json.str(row, "id");
        announcement.from = Json.str(row, "from");
        announcement.fromName = Json.str(row, "fromName");
        announcement.targetLabel = Json.str(row, "targetLabel");
        announcement.text = Json.str(row, "text");
        announcement.ts = Json.num(row, "ts", 0);
        addTexts(announcement.recipients, row.get("recipients"));
        addTexts(announcement.readBy, row.get("readBy"));
        return announcement;
    }

    private static void addTexts(List<String> target, Object values) {
        if (values == null) {
            return;
        }
        for (Object value : (List<?>) values) {
            target.add(String.valueOf(value));
        }
    }
}
