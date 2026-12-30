package models;

import entities.Department;
import utils.Json;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bảng departments trong db.json. Quản lý thêm, đổi tên, ẩn phòng ngay trên web. */
public final class DepartmentModel {
    private static final String[][] DEFAULTS = {
        {"tu-van", "Tư vấn"},
        {"ky-thuat", "Kỹ thuật"},
        {"thanh-toan", "Thanh toán"},
        {"bao-hanh", "Bảo hành"},
        {"khieu-nai", "Khiếu nại"},
    };

    /** mã phòng -> phòng ban */
    private static final Map<String, Department> departments = new LinkedHashMap<>();

    private DepartmentModel() {}

    public static List<Department> findAll() {
        return new ArrayList<>(departments.values());
    }

    public static Department findById(String id) {
        return departments.get(id);
    }

    public static boolean exists(String id) {
        return departments.containsKey(id);
    }

    /** Phòng đầu tiên đang hiện, dùng khi client không gửi phòng ban. */
    public static Department findDefault() {
        for (Department department : findAll()) {
            if (!department.hidden) {
                return department;
            }
        }
        return findAll().get(0);
    }

    /** Có phòng này và đang hiện, tức là nhận được khách mới. */
    public static boolean isVisible(String id) {
        Department department = findById(id);
        if (department == null) {
            return false;
        }
        return !department.hidden;
    }

    public static void save() {
        Database.save();
    }

    static void load(Object rows) throws IOException {
        departments.clear();
        if (rows == null) {
            createDefaults();
        } else {
            readRows(rows);
        }

        if (departments.isEmpty()) {
            throw new IOException("Bảng departments phải có ít nhất một phòng ban");
        }
    }

    private static void readRows(Object rows) {
        for (Map<String, Object> row : Json.rows(rows)) {
            String id = Json.str(row, "id");
            String name = Json.str(row, "name");
            boolean hidden = Json.bool(row, "hidden");
            add(id, name, hidden);
        }
    }

    private static void createDefaults() {
        for (String[] row : DEFAULTS) {
            add(row[0], row[1], false);
        }
    }

    public static void add(String id, String name, boolean hidden) {
        Department department = new Department();
        department.id = id;
        department.name = name;
        department.hidden = hidden;
        departments.put(id, department);
    }

    static List<Object> toJson() {
        List<Object> rows = new ArrayList<>();
        for (Department department : findAll()) {
            Map<String, Object> row = Json.obj("id", department.id, "name", department.name, "hidden", department.hidden);
            rows.add(row);
        }
        return rows;
    }
}
