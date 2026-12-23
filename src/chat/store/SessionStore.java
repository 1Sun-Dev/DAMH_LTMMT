package chat.store;

import chat.model.Session;
import chat.model.SessionStatus;
import chat.util.Json;
import chat.util.Log;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Lưu/đọc phiên chat, mỗi phiên một file data/sessions/<id>.json (thông tin + toàn bộ lịch sử). */
public final class SessionStore {
    private final Path dir;
    private final FileWriterThread writer;

    SessionStore(Path dir, FileWriterThread writer) throws IOException {
        this.dir = dir;
        this.writer = writer;
        Files.createDirectories(dir);
    }

    /** Chụp phiên thành JSON ngay (gọi khi đang giữ khoá state) rồi giao luồng riêng ghi file. */
    public void save(Session s) {
        String id = s.id, json = toJson(s);
        writer.execute(() -> write(id, json));
    }

    public List<Session> loadAll() {
        List<Session> list = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.json")) {
            for (Path p : ds) {
                try {
                    list.add(fromJson(new String(Files.readAllBytes(p), StandardCharsets.UTF_8)));
                } catch (Exception e) {
                    Log.warn("Bỏ qua file hỏng " + p.getFileName() + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            Log.error("Không đọc được thư mục phiên: " + e.getMessage());
        }
        return list;
    }

    /** Ghi ra file tạm rồi đổi tên (atomic) để không bao giờ có file ghi dở. */
    private void write(String id, String json) {
        try {
            Path tmp = dir.resolve(id + ".json.tmp");
            Files.write(tmp, json.getBytes(StandardCharsets.UTF_8));
            Path target = dir.resolve(id + ".json");
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            Log.error("Không ghi được phiên " + id + ": " + e.getMessage());
        }
    }

    private static String toJson(Session s) {
        return Json.stringify(Json.obj("id", s.id, "customerToken", s.customerToken, "tokenExpiresAt", s.tokenExpiresAt,
                "customerName", s.customerName, "issue", s.issue, "agent", s.agent, "status", s.status.name(),
                "createdAt", s.createdAt, "endedAt", s.endedAt, "rating", s.rating, "ratingComment", s.ratingComment,
                "messages", s.messages));
    }

    @SuppressWarnings("unchecked")
    private static Session fromJson(String json) {
        Map<String, Object> m = Json.parseObject(json);
        Session s = new Session();
        s.id = Json.str(m, "id");
        s.customerToken = Json.str(m, "customerToken");
        s.customerName = Json.str(m, "customerName");
        s.issue = Json.str(m, "issue");
        s.agent = Json.str(m, "agent");
        s.status = SessionStatus.valueOf(Json.str(m, "status"));
        s.createdAt = Json.num(m, "createdAt", 0);
        s.endedAt = Json.num(m, "endedAt", 0);
        // File cũ chưa có hạn token -> tính 24h từ lúc tạo phiên
        s.tokenExpiresAt = Json.num(m, "tokenExpiresAt", s.createdAt + 24 * 60 * 60 * 1000L);
        s.rating = (int) Json.num(m, "rating", 0);
        String rc = Json.str(m, "ratingComment");
        s.ratingComment = rc == null ? "" : rc;
        for (Object o : (List<Object>) m.get("messages")) {
            Map<String, Object> msg = (Map<String, Object>) o;
            s.messages.add(msg);
            s.seq = Math.max(s.seq, Json.num(msg, "id", 0));
            String cid = Json.str(msg, "cid");
            if (cid != null) s.cids.add(cid);
        }
        return s;
    }
}
