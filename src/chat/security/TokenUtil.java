package chat.security;

import java.security.SecureRandom;
import java.util.Base64;

/** Sinh token phiên cho khách và nhân viên. */
public final class TokenUtil {
    private static final SecureRandom RNG = new SecureRandom();

    private TokenUtil() {}

    /** Token ngẫu nhiên 192 bit, dạng base64url. */
    public static String newToken() {
        byte[] b = new byte[24];
        RNG.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
}
