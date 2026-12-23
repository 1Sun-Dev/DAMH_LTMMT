package utils;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

/** Sinh mã ngẫu nhiên. */
public final class TokenUtil {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private TokenUtil() {}

    /** Token bí mật dài 24 byte, không đoán được. */
    public static String newToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return ENCODER.encodeToString(bytes);
    }

    /** Mã ngắn 8 ký tự để đặt tên phiên, lời nhắn. Không dùng làm bí mật. */
    public static String newId() {
        String uuid = UUID.randomUUID().toString();
        return uuid.substring(0, 8);
    }
}
