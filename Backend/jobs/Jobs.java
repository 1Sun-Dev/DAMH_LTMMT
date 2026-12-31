package jobs;

import models.Database;
import utils.Log;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Việc chạy định kỳ mỗi giây. Giống setInterval(run, 1000). */
public final class Jobs {
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(Jobs::newThread);

    public void start() {
        timer.scheduleAtFixedRate(Jobs::run, 1, 1, TimeUnit.SECONDS);
    }

    public void stop() {
        timer.shutdownNow();
    }

    /** Lỗi thì ghi lại rồi chạy tiếp lần sau. Không bắt lỗi thì Java dừng luôn việc định kỳ. */
    private static void run() {
        try {
            synchronized (Database.LOCK) {
                AgentTimeoutJob.run();
                CustomerTimeoutJob.run();
                IdleChatJob.run();
                ReplyReminderJob.run();
            }
        } catch (RuntimeException e) {
            Log.error("Lỗi việc định kỳ: " + e);
        }
    }

    private static Thread newThread(Runnable task) {
        Thread thread = new Thread(task, "jobs");
        thread.setDaemon(true);
        return thread;
    }
}
