package models;

import entities.WorkHours;
import utils.Json;
import java.util.Map;

/** Bảng settings trong db.json: cài đặt chung của hệ thống. Hiện chỉ có giờ làm việc. */
public final class SettingModel {
    private static WorkHours hours = new WorkHours();

    private SettingModel() {}

    public static WorkHours findHours() {
        return hours;
    }

    public static void setHours(WorkHours newHours) {
        hours = newHours;
        Database.save();
    }

    static void load(Object saved) {
        hours = new WorkHours();
        if (saved == null) {
            return;
        }
        Map<String, Object> row = Json.asObject(Json.asObject(saved).get("hours"));
        hours.enabled = Json.bool(row, "enabled");
        hours.days = Json.str(row, "days");
        hours.open = Json.str(row, "open");
        hours.close = Json.str(row, "close");
    }

    static Map<String, Object> toJson() {
        return Json.obj("hours", hoursToJson());
    }

    public static Map<String, Object> hoursToJson() {
        return Json.obj("enabled", hours.enabled, "days", hours.days, "open", hours.open, "close", hours.close);
    }
}
