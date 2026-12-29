package services;

import configs.Config;
import constants.AppError;
import constants.Errors;
import constants.HttpStatus;

/**
 * Quy định về file được gửi: loại nào, nặng tối đa bao nhiêu, và nội dung thật có đúng loại không.
 * Toàn hàm thuần (không đụng dữ liệu), nên dễ test và dễ đọc.
 */
final class MediaRules {
    static final String IMAGE = "image";
    static final String VIDEO = "video";
    /** Đọc bấy nhiêu byte đầu file là đủ nhận ra mọi loại được phép. */
    static final int HEAD_BYTES = 16;

    private MediaRules() {}

    /** Loại trình duyệt khai báo -> "image" hoặc "video". Loại khác thì từ chối. */
    static String kindOf(String mime) {
        if (mime == null) {
            throw new AppError(Errors.FILE_TYPE_INVALID, HttpStatus.UNSUPPORTED_TYPE);
        }
        switch (mime) {
            case "image/jpeg":
            case "image/png":
            case "image/gif":
            case "image/webp":
                return IMAGE;
            case "video/mp4":
            case "video/webm":
                return VIDEO;
            default:
                throw new AppError(Errors.FILE_TYPE_INVALID, HttpStatus.UNSUPPORTED_TYPE);
        }
    }

    /**
     * Kiểm tra dung lượng TRƯỚC khi nhận file, dựa vào Content-Length,
     * để không phải nhận hết 1 GB rồi mới biết là quá lớn.
     */
    static void checkSize(String kind, long size) {
        if (size < 0) {
            throw new AppError(Errors.FILE_SIZE_MISSING, HttpStatus.LENGTH_REQUIRED);
        }
        if (size == 0) {
            throw new AppError(Errors.FILE_EMPTY);
        }
        if (kind.equals(IMAGE) && size > Config.maxImageBytes) {
            throw new AppError(Errors.IMAGE_TOO_LARGE, HttpStatus.TOO_LARGE);
        }
        if (kind.equals(VIDEO) && size > Config.maxVideoBytes) {
            throw new AppError(Errors.VIDEO_TOO_LARGE, HttpStatus.TOO_LARGE);
        }
    }

    /**
     * Nhận ra loại thật của file từ vài byte đầu ("magic number"), không tin đuôi file hay loại khai báo.
     * Ví dụ đổi tên trang web độc thành anh.jpg thì byte đầu không phải FF D8 FF nên bị từ chối.
     * Trả về null nếu không phải loại nào được phép.
     */
    static String detectMime(byte[] head) {
        if (startsWith(head, 0, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        if (startsWith(head, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return "image/png";
        }
        if (startsWith(head, 0, 'G', 'I', 'F', '8')) {
            return "image/gif";
        }
        if (startsWith(head, 0, 'R', 'I', 'F', 'F') && startsWith(head, 8, 'W', 'E', 'B', 'P')) {
            return "image/webp";
        }
        if (startsWith(head, 0, 0x1A, 0x45, 0xDF, 0xA3)) {
            return "video/webm";
        }
        if (startsWith(head, 4, 'f', 't', 'y', 'p') && !startsWith(head, 8, 'q', 't')) {
            return "video/mp4"; // "qt" là video .mov của QuickTime, trình duyệt ngoài Safari thường không phát được
        }
        return null;
    }

    /** Loại thật phải cùng nhóm với loại khai báo: khai ảnh mà gửi video (hay ngược lại) thì từ chối. */
    static String checkContent(byte[] head, String declaredKind) {
        String realMime = detectMime(head);
        if (realMime == null) {
            throw new AppError(Errors.FILE_CONTENT_MISMATCH, HttpStatus.UNSUPPORTED_TYPE);
        }
        String realKind = kindOf(realMime);
        if (!realKind.equals(declaredKind)) {
            throw new AppError(Errors.FILE_CONTENT_MISMATCH, HttpStatus.UNSUPPORTED_TYPE);
        }
        return realMime;
    }

    private static boolean startsWith(byte[] data, int offset, int... expected) {
        if (data.length < offset + expected.length) {
            return false;
        }
        for (int index = 0; index < expected.length; index++) {
            int actual = data[offset + index] & 0xFF;
            if (actual != expected[index]) {
                return false;
            }
        }
        return true;
    }
}
