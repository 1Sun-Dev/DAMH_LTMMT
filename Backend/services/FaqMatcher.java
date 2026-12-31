package services;

import entities.Faq;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Tìm câu hỏi thường gặp khớp với tin của khách. Toàn hàm thuần, không đụng dữ liệu.
 * Cách làm: bỏ dấu, viết thường, chỉ giữ chữ và số ("Đổi MẬT khẩu?" -> "doi mat khau"),
 * rồi xem tin có chứa trọn một cụm từ khóa không. Nhiều câu cùng khớp thì lấy câu có cụm dài nhất, vì cụ thể hơn
 * (khách hỏi "quên mật khẩu" thì "quên mật khẩu" thắng "mật khẩu").
 */
public final class FaqMatcher {
    private FaqMatcher() {}

    /** Câu khớp nhất, hoặc null nếu không câu nào khớp. */
    public static Faq best(List<Faq> faqs, String message) {
        String text = " " + normalize(message) + " ";
        Faq best = null;
        int bestLength = 0;
        for (Faq faq : faqs) {
            int length = longestMatch(faq, text);
            if (length > bestLength) {
                best = faq;
                bestLength = length;
            }
        }
        return best;
    }

    /** Độ dài cụm từ khóa dài nhất của câu này có trong tin; 0 là không khớp. */
    private static int longestMatch(Faq faq, String paddedText) {
        int longest = 0;
        for (String keyword : faq.keywords.split(",")) {
            String phrase = normalize(keyword);
            if (phrase.isEmpty()) {
                continue;
            }
            // Thêm khoảng trắng hai đầu để khớp trọn từ: "mat khau" không khớp nhầm vào "mat khauu"
            boolean found = paddedText.contains(" " + phrase + " ");
            if (found && phrase.length() > longest) {
                longest = phrase.length();
            }
        }
        return longest;
    }

    /** "  Đổi MẬT-khẩu? " -> "doi mat khau" */
    static String normalize(String text) {
        String noAccent = Normalizer.normalize(text, Normalizer.Form.NFD);
        noAccent = noAccent.replaceAll("\\p{M}", "");
        noAccent = noAccent.replace('đ', 'd').replace('Đ', 'D');
        String lower = noAccent.toLowerCase(Locale.ROOT);
        String onlyWords = lower.replaceAll("[^a-z0-9]+", " ");
        return onlyWords.trim();
    }
}
