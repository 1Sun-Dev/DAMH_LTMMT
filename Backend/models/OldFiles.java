package models;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import utils.Json;
import utils.JsonFile;
import utils.Log;

/**
 * Bản trước lưu mỗi bảng một file. Lần đầu chạy bản mới thì gom chúng vào db.json, để không mất tài khoản và tin cũ.
 * Các file cũ vẫn để nguyên, chỉ là không dùng tới nữa.
 */
final class OldFiles {
    private OldFiles() {}

    static Map<String, Object> read(Path dir) throws IOException {
        Map<String, Object> tables = new LinkedHashMap<>();
        tables.put("departments", readTable(dir.resolve("departments.json")));
        tables.put("agents", readTable(dir.resolve("agents.json")));
        tables.put("customers", readTable(dir.resolve("customers.json")));
        tables.put("notes", readTable(dir.resolve("notes.json")));
        tables.put("sessions", readSessions(dir.resolve("sessions")));
        tables.put("ratings", readRatings(dir.resolve("ratings.log")));
        return tables;
    }

    private static Object readTable(Path file) throws IOException {
        if (!Files.exists(file)) {
            return null;
        }
        return JsonFile.read(file);
    }

    /** Mỗi phiên chat một file. File hỏng thì bỏ qua. */
    private static List<Object> readSessions(Path folder) throws IOException {
        List<Object> rows = new ArrayList<>();
        if (!Files.exists(folder)) {
            return rows;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*.json")) {
            for (Path file : files) {
                addSession(rows, file);
            }
        }
        return rows;
    }

    private static void addSession(List<Object> rows, Path file) {
        try {
            rows.add(JsonFile.read(file));
        } catch (Exception e) {
            Log.warn("Bỏ qua file hỏng " + file.getFileName() + ": " + e.getMessage());
        }
    }

    /** Mỗi dòng một đánh giá. */
    private static List<Object> readRatings(Path file) throws IOException {
        List<Object> rows = new ArrayList<>();
        if (!Files.exists(file)) {
            return rows;
        }
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (!line.isEmpty()) {
                rows.add(Json.parse(line));
            }
        }
        return rows;
    }
}
