import jobs.Jobs;
import jobs.MonitorJob;
import middlewares.RateLimiter;
import models.Database;
import express.HttpRouter;
import express.Router;
import net.NetStats;
import net.WebServer;
import routes.Routes;
import services.LoginLockService;
import services.MediaService;
import services.RestoreService;
import java.io.IOException;
import java.nio.file.Path;

/** Dựng server: mở dữ liệu, gắn routes, mở cổng, chạy việc định kỳ. Giống app.js + server.js. */
public final class ChatApp {
    private final WebServer web;
    private final Jobs jobs = new Jobs();
    private final MonitorJob monitorJob = new MonitorJob();

    public ChatApp(int port, Path dataDir, Path webDir) throws IOException {
        Database.open(dataDir);
        RestoreService.restore();
        RateLimiter.reset();
        LoginLockService.reset();
        NetStats.reset();
        MediaService.reset();

        Router router = Routes.create();
        HttpRouter httpRouter = Routes.createHttp();
        web = new WebServer(port, webDir, router, httpRouter);
    }

    public void start() throws IOException {
        web.start();
        jobs.start();
        monitorJob.start();
    }

    public void stop() {
        web.stop();
        jobs.stop();
        monitorJob.stop();
        Database.close();
    }

    public int getPort() {
        return web.getPort();
    }
}
