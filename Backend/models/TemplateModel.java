package models;

import entities.Template;
import utils.Json;
import utils.TokenUtil;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bảng templates trong db.json: câu trả lời mẫu. */
public final class TemplateModel {
    /** Có sẵn vài câu để lần đầu mở lên không trống. */
    private static final String[][] DEFAULTS = {
        {"Chào khách", "Chào bạn, mình có thể giúp gì cho bạn ạ?"},
        {"Xin thông tin", "Bạn cho mình xin mã đơn hàng và số điện thoại đặt hàng để mình kiểm tra nhé."},
        {"Nhờ chờ", "Bạn chờ mình khoảng 2 phút để mình kiểm tra nhé."},
        {"Tạm biệt", "Cảm ơn bạn đã liên hệ. Cần gì thêm bạn cứ nhắn, chúc bạn một ngày vui!"},
    };

    /** mã câu -> câu mẫu */
    private static final Map<String, Template> templates = new LinkedHashMap<>();

    private TemplateModel() {}

    public static List<Template> findAll() {
        return new ArrayList<>(templates.values());
    }

    public static Template findById(String id) {
        return templates.get(id);
    }

    public static Template create(String title, String text) {
        return add(TokenUtil.newId(), title, text);
    }

    public static void remove(String id) {
        templates.remove(id);
    }

    public static void save() {
        Database.save();
    }

    static void load(Object rows) {
        templates.clear();
        if (rows == null) {
            createDefaults();
            return;
        }
        for (Map<String, Object> row : Json.rows(rows)) {
            String id = Json.str(row, "id");
            String title = Json.str(row, "title");
            String text = Json.str(row, "text");
            add(id, title, text);
        }
    }

    public static List<Object> toJson() {
        List<Object> rows = new ArrayList<>();
        for (Template template : templates.values()) {
            Map<String, Object> row = Json.obj("id", template.id, "title", template.title, "text", template.text);
            rows.add(row);
        }
        return rows;
    }

    private static void createDefaults() {
        for (String[] row : DEFAULTS) {
            create(row[0], row[1]);
        }
    }

    private static Template add(String id, String title, String text) {
        Template template = new Template();
        template.id = id;
        template.title = title;
        template.text = text;
        templates.put(id, template);
        return template;
    }
}
