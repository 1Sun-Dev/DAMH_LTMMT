package models;

import configs.Config;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import utils.Json;
import utils.JsonFile;
import utils.Log;

/**
 * "Database" của đồ án: một file db.json, bên trong mỗi khóa là một bảng (agents, customers, sessions...).
 * Lúc bật server thì đọc hết vào RAM. Lúc chạy chỉ đọc, sửa trong RAM, rồi ghi lại xuống file.
 */
public final class Database {
    /**
     * Ổ khóa chung. Mỗi kết nối chạy trên một luồng riêng, nên hai khách có thể cùng giành một chỗ trống.
     * Router giữ khóa này trong lúc xử lý, nhờ vậy mỗi lúc chỉ một yêu cầu được sửa dữ liệu.
     */
    public static final Object LOCK = new Object();

    private static Path file;
    private static ScheduledExecutorService writer;
    /** Đã hẹn ghi file rồi hay chưa. */
    private static final AtomicBoolean savePlanned = new AtomicBoolean();

    private static FileChannel lockChannel;

    private Database() {}

    public static void open(Path dir) throws IOException {
        Files.createDirectories(dir);
        lockFolder(dir);

        file = dir.resolve("db.json");
        writer = Executors.newSingleThreadScheduledExecutor(Database::newThread);
        savePlanned.set(false);

        try {
            loadTables(readTables(dir), dir);
        } catch (IOException e) {
            close();
            throw e;
        }
        save();
    }

    public static void close() {
        writer.shutdown();
        try {
            writer.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Log.error("Chưa kịp ghi hết db.json");
        }
        unlockFolder();
    }

    // ----- Đọc lúc bật server -----

    private static Map<String, Object> readTables(Path dir) throws IOException {
        if (!Files.exists(file)) {
            return OldFiles.read(dir);
        }
        try {
            return Json.asObject(JsonFile.read(file));
        } catch (RuntimeException e) {
            // Không được chạy tiếp với dữ liệu trống, vì lần ghi sau sẽ đè mất file của người dùng
            throw new IOException("db.json bị hỏng, hãy sửa lại rồi bật server: " + e.getMessage());
        }
    }

    /** Bảng nào chưa có thì là null, model tự tạo dữ liệu mẫu. Phòng ban phải đọc trước vì bảng khác cần tới. */
    private static void loadTables(Map<String, Object> tables, Path dir) throws IOException {
        DepartmentModel.load(tables.get("departments"));
        AgentModel.load(tables.get("agents"));
        CustomerModel.load(tables.get("customers"));
        SessionModel.load(tables.get("sessions"));
        NoteModel.load(tables.get("notes"));
        RatingModel.load(tables.get("ratings"));
        AuditModel.load(tables.get("audit"));
        TemplateModel.load(tables.get("templates"));
        SettingModel.load(tables.get("settings"));
        MediaModel.load(tables.get("media"), dir);
        AnnouncementModel.load(tables.get("announcements"));
        FaqModel.load(tables.get("faqs"));
        QueueModel.clear();
    }

    // ----- Ghi xuống file -----

    /**
     * Có dữ liệu vừa đổi: hẹn ghi file sau một chút.
     * Mười tin nhắn tới gần nhau thì chỉ ghi một lần, vì mỗi lần ghi là ghi cả file.
     */
    static void save() {
        boolean firstChange = savePlanned.compareAndSet(false, true);
        if (!firstChange) {
            return;
        }
        try {
            writer.schedule(Database::writeFile, Config.saveDelayMs, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            Log.warn("Server đang tắt, bỏ qua một lần ghi file");
        }
    }

    private static void writeFile() {
        savePlanned.set(false);
        String json;
        // Chỉ giữ khóa lúc chụp dữ liệu, còn ghi ra đĩa chậm hơn thì làm ngoài khóa
        synchronized (LOCK) {
            json = Json.stringify(toJson());
        }
        JsonFile.write(file, json);
    }

    private static Map<String, Object> toJson() {
        Map<String, Object> tables = new LinkedHashMap<>();
        tables.put("departments", DepartmentModel.toJson());
        tables.put("agents", AgentModel.toJson());
        tables.put("customers", CustomerModel.toJson());
        tables.put("sessions", SessionModel.toJson());
        tables.put("notes", NoteModel.toJson());
        tables.put("ratings", RatingModel.toJson());
        tables.put("media", MediaModel.toJson());
        tables.put("audit", AuditModel.toJson());
        tables.put("templates", TemplateModel.toJson());
        tables.put("settings", SettingModel.toJson());
        tables.put("announcements", AnnouncementModel.toJson());
        tables.put("faqs", FaqModel.toJson());
        return tables;
    }

    private static Thread newThread(Runnable task) {
        Thread thread = new Thread(task, "luu-file");
        thread.setDaemon(true);
        return thread;
    }

    // ----- Mỗi thư mục dữ liệu chỉ cho một server dùng -----

    /** Hai server cùng ghi một db.json thì bên ghi sau xóa mất dữ liệu của bên ghi trước. */
    private static void lockFolder(Path dir) throws IOException {
        lockChannel = FileChannel.open(dir.resolve("db.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        if (!tryLock()) {
            lockChannel.close();
            throw new IOException("Thư mục " + dir + " đang được một server khác dùng, hãy tắt server đó trước");
        }
    }

    private static boolean tryLock() throws IOException {
        try {
            FileLock lock = lockChannel.tryLock();
            return lock != null;
        } catch (OverlappingFileLockException e) {
            return false;
        }
    }

    private static void unlockFolder() {
        try {
            lockChannel.close();
        } catch (IOException e) {
            Log.warn("Không mở khóa được thư mục dữ liệu: " + e.getMessage());
        }
    }
}
