package models;

import entities.Note;
import utils.Json;
import utils.JsonFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bảng lời nhắn của khách, file notes.json. */
public final class NoteModel {
    /** mã lời nhắn -> lời nhắn */
    private static final Map<String, Note> notes = new LinkedHashMap<>();
    private static Path file;

    private NoteModel() {}

    public static Note findById(String id) {
        return notes.get(id);
    }

    /** Các lời nhắn chưa ai xử lý. */
    public static List<Note> findOpen() {
        List<Note> open = new ArrayList<>();
        for (Note note : notes.values()) {
            if (note.doneBy == null) {
                open.add(note);
            }
        }
        return open;
    }

    public static void add(Note note) {
        notes.put(note.id, note);
    }

    public static void save() {
        List<Object> rows = new ArrayList<>();
        for (Note note : notes.values()) {
            rows.add(toJson(note));
        }
        JsonFile.save(file, rows);
    }

    static void load(Path dir) throws IOException {
        notes.clear();
        file = dir.resolve("notes.json");
        if (!Files.exists(file)) {
            return;
        }

        for (Map<String, Object> row : Json.rows(JsonFile.read(file))) {
            add(fromJson(row));
        }
    }

    private static Map<String, Object> toJson(Note note) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", note.id);
        row.put("sessionId", note.sessionId);
        row.put("department", note.department);
        row.put("name", note.name);
        row.put("contact", note.contact);
        row.put("issue", note.issue);
        row.put("text", note.text);
        row.put("ts", note.ts);
        row.put("doneBy", note.doneBy);
        return row;
    }

    private static Note fromJson(Map<String, Object> row) {
        Note note = new Note();
        note.id = Json.str(row, "id");
        note.sessionId = Json.str(row, "sessionId");
        note.department = Json.str(row, "department");
        note.name = Json.str(row, "name");
        note.contact = Json.str(row, "contact");
        note.issue = Json.str(row, "issue");
        note.text = Json.str(row, "text");
        note.ts = Json.num(row, "ts", 0);
        note.doneBy = Json.str(row, "doneBy");
        return note;
    }
}
