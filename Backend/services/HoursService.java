package services;

import constants.AppError;
import constants.Errors;
import entities.User;
import entities.WorkHours;
import models.SettingModel;
import utils.Json;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Giờ làm việc. Ngoài giờ thì khách được mời để lại lời nhắn, nhưng không bị cấm nhắn:
 * nếu có nhân viên trực thêm giờ thì họ vẫn nhận khách như thường.
 */
public final class HoursService {
    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");

    private HoursService() {}

    public static void save(User user, WorkHours hours) {
        if (hours.open.compareTo(hours.close) >= 0) {
            throw new AppError(Errors.HOURS_INVALID);
        }
        SettingModel.setHours(hours);

        if (hours.enabled) {
            AuditService.write(user, "Đặt giờ làm việc " + textOf(hours));
        } else {
            AuditService.write(user, "Tắt giờ làm việc");
        }
        NotifyService.hoursToManagers();
    }

    /** Gửi cho khách: bây giờ có trong giờ không, và giờ làm là mấy giờ. */
    public static Map<String, Object> view() {
        WorkHours hours = SettingModel.findHours();
        boolean open = isOpen(hours, LocalDateTime.now());
        return Json.obj("open", open, "text", textOf(hours));
    }

    public static boolean isOpen(WorkHours hours, LocalDateTime now) {
        if (!hours.enabled) {
            return true;
        }
        String day = String.valueOf(now.getDayOfWeek().getValue());
        if (!hours.days.contains(day)) {
            return false;
        }
        String time = now.format(HOUR_MINUTE);
        return time.compareTo(hours.open) >= 0 && time.compareTo(hours.close) < 0;
    }

    /** "08:00 - 17:30, T2, T3, T4, T5, T6" */
    private static String textOf(WorkHours hours) {
        StringBuilder text = new StringBuilder();
        text.append(hours.open);
        text.append(" - ");
        text.append(hours.close);
        for (String day : hours.days.split(",")) {
            text.append(", ");
            text.append(dayName(day));
        }
        return text.toString();
    }

    private static String dayName(String day) {
        if (day.equals("7")) {
            return "CN";
        }
        int number = Integer.parseInt(day) + 1;
        return "T" + number;
    }
}
