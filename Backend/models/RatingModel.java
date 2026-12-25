package models;

import entities.Session;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bảng ratings trong db.json: mỗi lần khách chấm sao là thêm một dòng. */
public final class RatingModel {
    private static final List<Object> ratings = new ArrayList<>();

    private RatingModel() {}

    public static void add(Session session) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("sessionId", session.id);
        row.put("agent", session.agent);
        row.put("customer", session.customerName);
        row.put("stars", session.rating);
        row.put("comment", session.ratingComment);
        row.put("ts", System.currentTimeMillis());
        ratings.add(row);
        Database.save();
    }

    static void load(Object rows) {
        ratings.clear();
        if (rows != null) {
            ratings.addAll((List<?>) rows);
        }
    }

    static List<Object> toJson() {
        return ratings;
    }
}
