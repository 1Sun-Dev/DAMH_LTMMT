package chat.store;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * MỘT luồng riêng chuyên ghi file, để không giữ khoá nghiệp vụ lâu.
 * Chỉ có một luồng nên thứ tự ghi được bảo toàn.
 */
final class FileWriterThread {
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "luu-file");
        t.setDaemon(true);
        return t;
    });

    void execute(Runnable task) { writer.execute(task); }

    /** Chờ ghi xong mọi thứ (khi tắt server). */
    void flush() {
        writer.shutdown();
        try { writer.awaitTermination(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
    }
}
