package models;

import entities.Faq;
import utils.Json;
import utils.TokenUtil;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bảng faqs trong db.json: câu hỏi thường gặp cho bot trả lời tự động. */
public final class FaqModel {
    /** Vài câu có sẵn để lần đầu chạy đã thấy bot hoạt động. */
    private static final String[][] DEFAULTS = {
        {"đổi mật khẩu, quên mật khẩu, mật khẩu",
            "Bạn bấm vào ảnh đại diện ở góc trên bên phải, kéo xuống phần Đổi mật khẩu. Nếu quên mật khẩu, nhân viên sẽ hướng dẫn khi tới lượt bạn."},
        {"giờ làm việc, mấy giờ, mở cửa, ngoài giờ",
            "Bộ phận hỗ trợ trực từ 8:00 đến 17:00 các ngày trong tuần. Ngoài giờ bạn vẫn có thể để lại lời nhắn."},
        {"đơn hàng, mã đơn, kiểm tra đơn",
            "Bạn gửi giúp mã đơn hàng và số điện thoại đặt hàng ngay tại đây, nhân viên sẽ kiểm tra khi tới lượt bạn."},
        {"đổi trả, hoàn tiền, trả hàng",
            "Sản phẩm được đổi trả trong 7 ngày nếu còn nguyên tem và hóa đơn. Bạn chuẩn bị sẵn ảnh sản phẩm để nhân viên xử lý nhanh hơn."},
        {"phí ship, phí vận chuyển, phí giao hàng",
            "Đơn từ 300.000đ được miễn phí giao hàng; đơn nhỏ hơn phí từ 20.000đ tùy khu vực."},
    };

    /** mã câu -> câu hỏi */
    private static final Map<String, Faq> faqs = new LinkedHashMap<>();

    private FaqModel() {}

    public static List<Faq> findAll() {
        return new ArrayList<>(faqs.values());
    }

    public static Faq findById(String id) {
        return faqs.get(id);
    }

    public static Faq create(String keywords, String answer) {
        return add(TokenUtil.newId(), keywords, answer);
    }

    public static void remove(String id) {
        faqs.remove(id);
    }

    public static void save() {
        Database.save();
    }

    /** Bảng chưa có (lần đầu chạy, db.json bản cũ) thì tạo câu mẫu. */
    static void load(Object rows) {
        faqs.clear();
        if (rows == null) {
            createDefaults();
            return;
        }
        for (Map<String, Object> row : Json.rows(rows)) {
            add(Json.str(row, "id"), Json.str(row, "keywords"), Json.str(row, "answer"));
        }
    }

    public static List<Object> toJson() {
        List<Object> rows = new ArrayList<>();
        for (Faq faq : faqs.values()) {
            rows.add(Json.obj("id", faq.id, "keywords", faq.keywords, "answer", faq.answer));
        }
        return rows;
    }

    private static void createDefaults() {
        for (String[] row : DEFAULTS) {
            create(row[0], row[1]);
        }
    }

    private static Faq add(String id, String keywords, String answer) {
        Faq faq = new Faq();
        faq.id = id;
        faq.keywords = keywords;
        faq.answer = answer;
        faqs.put(id, faq);
        return faq;
    }
}
