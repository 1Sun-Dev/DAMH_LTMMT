package utils;

import java.text.Normalizer;
import java.util.Locale;

/** Đưa chữ tiếng Việt về dạng không dấu, để tìm kiếm và đặt mã. */
public final class TextUtil {
    private static final String ACCENTS = "\\p{M}+";

    private TextUtil() {}

    /** "Nguyễn Thị ĐÀO" -> "nguyen thi dao" */
    public static String plain(String text) {
        if (text == null) {
            return "";
        }
        // Tách "ế" thành "e" và các dấu, rồi bỏ các dấu đi
        String split = Normalizer.normalize(text, Normalizer.Form.NFD);
        String noAccent = split.replaceAll(ACCENTS, "");
        String lower = noAccent.toLowerCase(Locale.ROOT);
        // Chữ đ là một chữ riêng, không phải d có dấu, nên phải tự đổi
        return lower.replace('đ', 'd');
    }

    /** "Đổi trả hàng" -> "doi-tra-hang" */
    public static String slug(String text) {
        String slug = plain(text);
        slug = slug.replaceAll("[^a-z0-9]+", "-");
        slug = slug.replaceAll("^-|-$", "");
        return slug;
    }
}
