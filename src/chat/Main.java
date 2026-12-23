package chat;

import chat.util.Log;
import chat.util.StartupBanner;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Điểm khởi động: đọc tham số dòng lệnh rồi chạy ChatApp.
 * java -cp out chat.Main [cổng] [--data thư_mục] [--web thư_mục]
 */
public final class Main {
    private static final long AGENT_GRACE_MS = 30_000; // giữ khách cho nhân viên rớt mạng tối đa 30s

    private Main() {}

    public static void main(String[] args) throws Exception {
        int port = 8080;
        Path data = Paths.get("data"), web = Paths.get("web");
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            if ((a.equals("--port") || a.equals("-p")) && i + 1 < args.length) port = Integer.parseInt(args[++i]);
            else if (a.equals("--data") && i + 1 < args.length) data = Paths.get(args[++i]);
            else if (a.equals("--web") && i + 1 < args.length) web = Paths.get(args[++i]);
            else if (a.matches("\\d+")) port = Integer.parseInt(a);
            else {
                System.out.println("Cách dùng: java -cp out chat.Main [cổng] [--data thư_mục] [--web thư_mục]");
                return;
            }
        }
        ChatApp app = new ChatApp(port, data, web, AGENT_GRACE_MS);
        app.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            Log.info("Đang tắt server, lưu dữ liệu...");
            app.stop();
        }, "tat-server"));

        StartupBanner.print(app.web.getPort());
    }
}
