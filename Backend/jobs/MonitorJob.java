package jobs;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import services.MonitorService;
import utils.Log;

/**
 * Mỗi giây gửi số liệu mạng cho quản lý đang mở xem.
 * Có luồng riêng, không đi chung với Jobs: Jobs phải chờ khóa của phần chat, còn việc này thì không.
 */
public final class MonitorJob {
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(MonitorJob::newThread);

    public void start() {
        MonitorService.reset();
        timer.scheduleAtFixedRate(MonitorJob::run, 1, 1, TimeUnit.SECONDS);
    }

    public void stop() {
        timer.shutdownNow();
    }

    /** Không bắt lỗi thì Java dừng luôn việc định kỳ. */
    private static void run() {
        try {
            MonitorService.tick();
        } catch (RuntimeException e) {
            Log.error("Lỗi giám sát mạng: " + e);
        }
    }

    private static Thread newThread(Runnable task) {
        Thread thread = new Thread(task, "giam-sat");
        thread.setDaemon(true);
        return thread;
    }
}
