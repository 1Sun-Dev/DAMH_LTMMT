package utils;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Ghi log ra console theo định dạng dễ đọc: giờ, mức, luồng, nội dung. */
public final class Log {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    public static volatile boolean quiet = false;

    private Log() {}

    public static void info(String msg) { print("INFO ", msg); }
    public static void warn(String msg) { print("WARN ", msg); }
    public static void error(String msg) { print("ERROR", msg); }

    // synchronized để các dòng log của nhiều luồng không chen lẫn vào nhau
    private static synchronized void print(String level, String msg) {
        if (quiet) {
            return;
        }
        System.out.println(LocalTime.now().format(FMT) + " " + level + " [" + Thread.currentThread().getName() + "] " + msg);
    }
}
