package models;

import entities.Session;
import utils.JsonFile;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Bảng đánh giá, file ratings.log, mỗi dòng một đánh giá. */
public final class RatingModel {
    private static Path file;

    private RatingModel() {}

    public static void add(Session session) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("sessionId", session.id);
        row.put("agent", session.agent);
        row.put("customer", session.customerName);
        row.put("stars", session.rating);
        row.put("comment", session.ratingComment);
        row.put("ts", System.currentTimeMillis());
        JsonFile.append(file, row);
    }

    static void load(Path dir) {
        file = dir.resolve("ratings.log");
    }
}
