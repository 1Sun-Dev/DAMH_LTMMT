package utils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Đọc và ghi file JSON.
 * Ghi file chậm nên giao cho một luồng riêng. Chỉ có một luồng nên file được ghi đúng thứ tự.
 */
public final class JsonFile {
    private static ExecutorService writer;

    private JsonFile() {}

    public static void start() {
        writer = Executors.newSingleThreadExecutor(JsonFile::newThread);
    }

    /** Chờ ghi xong mọi thứ rồi mới dừng. */
    public static void stop() {
        writer.shutdown();
        try {
            writer.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Log.error("Chưa kịp ghi hết file");
        }
    }

    public static Object read(Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        String json = new String(bytes, StandardCharsets.UTF_8);
        return Json.parse(json);
    }

    /** Đổi sang chuỗi JSON ngay, còn việc ghi thì làm sau. */
    public static void save(Path file, Object data) {
        String json = Json.stringify(data);
        runLater(() -> write(file, json));
    }

    /** Thêm một dòng vào cuối file. */
    public static void append(Path file, Object data) {
        String line = Json.stringify(data) + "\n";
        runLater(() -> writeLine(file, line));
    }

    /** Server đang tắt thì luồng ghi đã đóng: khách rớt kết nối muộn, không cần ghi nữa. */
    private static void runLater(Runnable task) {
        try {
            writer.execute(task);
        } catch (RejectedExecutionException e) {
            Log.warn("Server đang tắt, bỏ qua một lần ghi file");
        }
    }

    private static Thread newThread(Runnable task) {
        Thread thread = new Thread(task, "luu-file");
        thread.setDaemon(true);
        return thread;
    }

    /** Ghi ra file tạm rồi đổi tên, để mất điện giữa chừng cũng không hỏng file cũ. */
    private static void write(Path file, String json) {
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.write(temp, json.getBytes(StandardCharsets.UTF_8));
            replace(temp, file);
        } catch (IOException e) {
            Log.error("Không ghi được " + file.getFileName() + ": " + e.getMessage());
        }
    }

    private static void replace(Path temp, Path file) throws IOException {
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void writeLine(Path file, String line) {
        byte[] bytes = line.getBytes(StandardCharsets.UTF_8);
        try {
            Files.write(file, bytes, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            Log.error("Không ghi được " + file.getFileName() + ": " + e.getMessage());
        }
    }
}
