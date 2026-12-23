package models;

import entities.Department;
import utils.Json;
import utils.JsonFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bảng phòng ban, file departments.json. Thêm phòng thì sửa file đó, không sửa code. */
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

    /** Phòng đầu danh sách, dùng khi client không gửi phòng ban. */
    public static Department findDefault() {
        return findAll().get(0);
    }

    static void load(Path dir) throws IOException {
        departments.clear();
        Path file = dir.resolve("departments.json");

        if (Files.exists(file)) {
            readFile(file);
        } else {
            createDefaults();
            JsonFile.save(file, toJson());
        }

        if (departments.isEmpty()) {
            throw new IOException("departments.json phải có ít nhất một phòng ban");
        }
    }

    private static void readFile(Path file) throws IOException {
        for (Map<String, Object> row : Json.rows(JsonFile.read(file))) {
            String id = Json.str(row, "id");
            String name = Json.str(row, "name");
            add(id, name);
        }
    }

    private static void createDefaults() {
        for (String[] row : DEFAULTS) {
            add(row[0], row[1]);
        }
    }

    private static void add(String id, String name) {
        Department department = new Department();
        department.id = id;
        department.name = name;
        departments.put(id, department);
    }

    private static List<Object> toJson() {
        List<Object> rows = new ArrayList<>();
        for (Department department : findAll()) {
            Map<String, Object> row = Json.obj("id", department.id, "name", department.name);
            rows.add(row);
        }
        return rows;
    }
}
