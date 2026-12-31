package controllers;

import configs.Config;
import constants.AppError;
import constants.Errors;
import constants.Limits;
import express.Request;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * Chuẩn hóa dữ liệu người dùng gửi lên, trước khi đưa cho service. Giống bước validate bằng Joi/Zod bên Express.
 * Service nhận được gì từ đây thì dữ liệu đó đã sạch, chỉ còn phải lo nghiệp vụ.
 */
final class Input {
    private static final String USERNAME_PATTERN = "[a-z0-9_.]{3,30}";
    /** Ký tự điều khiển không nhìn thấy được, trừ xuống dòng và tab. */
    private static final String HIDDEN_CHARS = "[\\p{Cntrl}&&[^\\n\\t]]";
    /** Mã file là token base64url: chỉ chữ, số, '-' và '_'. Chặn luôn "../" hay "/" trên đường dẫn. */
    private static final String FILE_ID_PATTERN = "[A-Za-z0-9_-]{1,64}";
    /** 8-20 ký tự: chữ số, có thể có +, khoảng trắng, chấm, gạch ngang. Ví dụ "0901 234 567", "+84-901.234.567". */
    private static final String PHONE_PATTERN = "\\+?[0-9][0-9 .-]{6,18}[0-9]";
    /** Kiểm tra kiểu "có chữ, có @, có dấu chấm sau @". Đủ để bắt gõ nhầm, không cố kiểm tra hết chuẩn email. */
    private static final String EMAIL_PATTERN = "[^@\\s]+@[^@\\s]+\\.[^@\\s]+";

    private static final String DAYS_PATTERN = "[1-7](,[1-7]){0,6}";
    private static final String TIME_PATTERN = "([01][0-9]|2[0-3]):[0-5][0-9]";

    private Input() {}

    /** Chữ một dòng, bắt buộc: "  Lan   Anh " -> "Lan Anh". */
    static String line(Request req, String key, int max, String error) {
        String text = clean(req.text(key));
        text = text.replaceAll("\\s+", " ");
        checkRequired(text, error);
        checkLength(text, max, error);
        return text;
    }

    /** Chữ nhiều dòng, bắt buộc. Giữ nguyên chỗ xuống dòng. */
    static String paragraph(Request req, String key, int max, String error) {
        String text = clean(req.text(key));
        checkRequired(text, error);
        checkLength(text, max, error);
        return text;
    }

    /** Chữ không bắt buộc. Thiếu thì là chuỗi rỗng, dài quá thì cắt bớt. */
    static String optional(Request req, String key, int max) {
        String text = clean(req.text(key));
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, max);
    }

    /** Tin nhắn: trống và quá dài là hai câu báo lỗi khác nhau. */
    static String message(Request req, String key) {
        String text = clean(req.text(key));
        checkRequired(text, Errors.MESSAGE_EMPTY);
        checkLength(text, Limits.MESSAGE, Errors.MESSAGE_TOO_LONG);
        return text;
    }

    /** Mã do hệ thống sinh ra (phòng ban, phiên, tin nhắn). Thiếu hoặc dài bất thường thì coi như không có. */
    static String id(Request req, String key) {
        return id(req.text(key));
    }

    /** Như trên, cho chữ lấy từ URL hay header của yêu cầu HTTP. */
    static String id(String id) {
        if (id == null) {
            return null;
        }
        id = id.trim();
        if (id.isEmpty() || id.length() > Limits.ID) {
            return null;
        }
        return id;
    }

    /** Số điện thoại không bắt buộc: để trống thì "", có nhập thì phải đúng mẫu. */
    static String phone(Request req, String key) {
        String phone = clean(req.text(key));
        if (phone.isEmpty()) {
            return "";
        }
        if (phone.length() > Limits.PHONE || !phone.matches(PHONE_PATTERN)) {
            throw new AppError(Errors.PHONE_INVALID);
        }
        return phone;
    }

    /** Email không bắt buộc, viết thường: " Lan@Gmail.com " -> "lan@gmail.com". */
    static String email(Request req, String key) {
        String email = clean(req.text(key)).toLowerCase(Locale.ROOT);
        if (email.isEmpty()) {
            return "";
        }
        if (email.length() > Limits.EMAIL || !email.matches(EMAIL_PATTERN)) {
            throw new AppError(Errors.EMAIL_INVALID);
        }
        return email;
    }

    /** Gửi thông báo cho ai: all, department hoặc agent. Khác thì báo lỗi. */
    static String announcementTarget(Request req, String key) {
        String target = clean(req.text(key));
        boolean valid = target.equals("all") || target.equals("department") || target.equals("agent");
        if (!valid) {
            throw new AppError(Errors.ANNOUNCEMENT_TARGET_INVALID);
        }
        return target;
    }

    /** Mã file trên đường dẫn /files/<mã>. Sai mẫu thì null, service sẽ báo không tìm thấy. */
    static String fileId(String raw) {
        if (raw == null || !raw.matches(FILE_ID_PATTERN)) {
            return null;
        }
        return raw;
    }

    /** Loại file trong header Content-Type: " Image/PNG; charset=x " -> "image/png". Thiếu thì null. */
    static String mimeType(String raw) {
        if (raw == null) {
            return null;
        }
        String mime = raw;
        int semicolon = mime.indexOf(';');
        if (semicolon >= 0) {
            mime = mime.substring(0, semicolon);
        }
        return mime.trim().toLowerCase(Locale.ROOT);
    }

    /** Tên đăng nhập có sẵn: " NV1 " -> "nv1". */
    static String username(Request req, String key) {
        String username = clean(req.text(key));
        return username.toLowerCase(Locale.ROOT);
    }

    /** Tên đăng nhập sắp tạo, phải đúng mẫu. */
    static String newUsername(Request req, String key) {
        String username = username(req, key);
        if (!username.matches(USERNAME_PATTERN)) {
            throw new AppError(Errors.USERNAME_INVALID);
        }
        return username;
    }

    /** Mật khẩu để đăng nhập. Không cắt khoảng trắng, vì đó có thể là một phần của mật khẩu. */
    static String password(Request req, String key) {
        String password = req.text(key);
        if (password == null || password.length() > Limits.PASSWORD_MAX) {
            return "";
        }
        return password;
    }

    /** Mật khẩu sắp tạo, phải đủ dài. */
    static String newPassword(Request req, String key) {
        String password = password(req, key);
        if (password.length() < Limits.PASSWORD_MIN) {
            throw new AppError(Errors.PASSWORD_INVALID);
        }
        return password;
    }

    static int stars(Request req, String key) {
        long stars = req.number(key);
        if (stars < 1 || stars > 5) {
            throw new AppError(Errors.STARS_INVALID);
        }
        return (int) stars;
    }

    /** Số khách tối đa của một nhân viên. */
    static int maxSessions(Request req, String key) {
        long max = req.number(key);
        if (max < 1 || max > Config.highestMaxSessions) {
            throw new AppError(Errors.MAX_SESSIONS_INVALID);
        }
        return (int) max;
    }

    /** Ngày dạng "2026-12-30", đúng kiểu ô chọn ngày của trình duyệt gửi lên. */
    static LocalDate date(Request req, String key) {
        String text = clean(req.text(key));
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new AppError(Errors.DATE_INVALID);
        }
    }

    /** Báo cáo có một dòng cho mỗi ngày, nên khoảng ngày phải có giới hạn. */
    static void checkRange(LocalDate from, LocalDate to) {
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days < 1 || days > Config.maxReportDays) {
            throw new AppError(Errors.RANGE_INVALID);
        }
    }

    /** Các thứ làm việc: "1,2,3" là thứ Hai, Ba, Tư. */
    static String days(Request req, String key) {
        String days = clean(req.text(key));
        if (!days.matches(DAYS_PATTERN)) {
            throw new AppError(Errors.DAYS_INVALID);
        }
        return days;
    }

    /** Giờ dạng "08:00". */
    static String time(Request req, String key) {
        String time = clean(req.text(key));
        if (!time.matches(TIME_PATTERN)) {
            throw new AppError(Errors.TIME_INVALID);
        }
        return time;
    }

    /** Bỏ ký tự ẩn và khoảng trắng hai đầu. Thiếu thì là chuỗi rỗng. */
    private static String clean(String input) {
        if (input == null) {
            return "";
        }
        // Chữ "ế" có thể được gõ thành 1 ký tự hoặc 2 ký tự ghép lại, đưa hết về 1 kiểu
        String text = Normalizer.normalize(input, Normalizer.Form.NFC);
        text = text.replace("\r\n", "\n");
        text = text.replaceAll(HIDDEN_CHARS, "");
        return text.trim();
    }

    private static void checkRequired(String text, String error) {
        if (text.isEmpty()) {
            throw new AppError(error);
        }
    }

    private static void checkLength(String text, int max, String error) {
        if (text.length() > max) {
            throw new AppError(error);
        }
    }
}
