package models;

import configs.Config;
import utils.Json;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Bảng audit trong db.json: quản lý nào đã làm gì, lúc nào. Chỉ có thêm và đọc, cố ý không có hàm sửa hay xóa. */
public final class AuditModel {
    private static final List<Object> rows = new ArrayList<>();

    private AuditModel() {}

    public static void add(String username, String name, String text) {
        Map<String, Object> row = Json.obj(
            "ts", System.currentTimeMillis(),
            "username", username,
            "name", name,
            "text", text
        );
        rows.add(row);
        // Mỗi lần lưu là ghi cả file, nên không để bảng này dài mãi
        if (rows.size() > Config.maxAuditRows) {
            rows.remove(0);
        }
        Database.save();
    }

    /** Các dòng gần nhất, mới trước cũ sau. */
    public static List<Object> findLatest(int limit) {
        List<Object> latest = new ArrayList<>();
        for (int i = rows.size() - 1; i >= 0; i--) {
            if (latest.size() == limit) {
                break;
            }
            latest.add(rows.get(i));
        }
        return latest;
    }

    static void load(Object saved) {
        rows.clear();
        if (saved != null) {
            rows.addAll((List<?>) saved);
        }
    }

    static List<Object> toJson() {
        return rows;
    }
}
