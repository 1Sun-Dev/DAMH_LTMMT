package utils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Đổi qua lại giữa mốc thời gian (ms) và ngày, theo giờ của máy chạy server. */
public final class DateUtil {
    private DateUtil() {}

    public static LocalDate dayOf(long ts) {
        Instant moment = Instant.ofEpochMilli(ts);
        return moment.atZone(ZoneId.systemDefault()).toLocalDate();
    }

    /** 0 giờ của ngày đó, tính bằng ms. */
    public static long startOf(LocalDate day) {
        return day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
