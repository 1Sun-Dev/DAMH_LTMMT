package chat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Lưu trữ bằng file trong thư mục data/:
 *   data/agents.json          tài khoản nhân viên (mật khẩu đã băm)
 *   data/sessions/<id>.json   mỗi phiên chat một file (thông tin + toàn bộ lịch sử)
 *   data/ratings.log          mỗi dòng một đánh giá (JSON)
 * Việc ghi file chạy trên MỘT luồng riêng (executor) để không giữ khoá nghiệp vụ lâu;
 * một luồng duy nhất nên thứ tự ghi được bảo toàn.
 */
public final class Store {
    private final Path dir;
    private final Path sessionsDir;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "luu-file");
        t.setDaemon(true);
        return t;
    });

    public Store(Path dir) throws IOException {
        this.dir = dir;
        this.sessionsDir = dir.resolve("sessions");
        Files.createDirectories(sessionsDir);
    }

    /** Ghi file phiên: ghi ra file tạm rồi đổi tên (atomic) để không bao giờ có file ghi dở. */
    public void saveSession(String id, String json) {
        writer.execute(() -> {
            try {
                Path tmp = sessionsDir.resolve(id + ".json.tmp");
                Files.write(tmp, json.getBytes(StandardCharsets.UTF_8));
                Path target = sessionsDir.resolve(id + ".json");
                try {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                Log.error("Không ghi được phiên " + id + ": " + e.getMessage());
            }
        });
    }

    public void appendRating(String jsonLine) {
        writer.execute(() -> {
            try {
                Files.write(dir.resolve("ratings.log"), (jsonLine + "\n").getBytes(StandardCharsets.UTF_8),
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                Log.error("Không ghi được đánh giá: " + e.getMessage());
            }
        });
    }

    public List<Map<String, Object>> loadSessions() {
        List<Map<String, Object>> list = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(sessionsDir, "*.json")) {
            for (Path p : ds) {
                try {
                    list.add(Json.parseObject(new String(Files.readAllBytes(p), StandardCharsets.UTF_8)));
                } catch (Exception e) {
                    Log.warn("Bỏ qua file hỏng " + p.getFileName() + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            Log.error("Không đọc được thư mục phiên: " + e.getMessage());
        }
        return list;
    }

    /** Đọc tài khoản nhân viên; nếu chưa có file thì tạo 2 tài khoản demo. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> loadOrCreateAgents() throws IOException {
        Path f = dir.resolve("agents.json");
        if (!Files.exists(f)) {
            List<Object> demo = new ArrayList<>();
            demo.add(Json.obj("username", "nv1", "name", "Nguyễn Văn An", "password", PasswordUtil.hash("matkhau1")));
            demo.add(Json.obj("username", "nv2", "name", "Trần Thị Bình", "password", PasswordUtil.hash("matkhau2")));
            Files.write(f, Json.stringify(demo).getBytes(StandardCharsets.UTF_8));
            Log.info("Đã tạo 2 tài khoản demo trong " + f);
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : (List<Object>) Json.parse(new String(Files.readAllBytes(f), StandardCharsets.UTF_8))) {
            out.add((Map<String, Object>) o);
        }
        return out;
    }

    /** Chờ ghi xong mọi thứ (khi tắt server). */
    public void flush() {
        writer.shutdown();
        try { writer.awaitTermination(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
    }
}
