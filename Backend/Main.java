import configs.Config;
import utils.Log;
import utils.StartupBanner;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Điểm khởi động, giống server.js.
 * Cách dùng: java -cp out Main [cổng] [--data thư_mục] [--web thư_mục] [--test]
 */
public final class Main {
    private static int port = 8080;
    private static Path dataDir = Paths.get("data");
    private static Path webDir = Paths.get("web-dist");

    private Main() {}

    public static void main(String[] args) throws Exception {
        boolean valid = readArgs(args);
        if (!valid) {
            System.out.println("Cách dùng: java -cp out Main [cổng] [--data thư_mục] [--web thư_mục] [--test]");
            return;
        }

        ChatApp app = new ChatApp(port, dataDir, webDir);
        app.start();
        // Bấm Ctrl+C thì lưu dữ liệu rồi mới tắt
        Runtime.getRuntime().addShutdownHook(new Thread(app::stop));

        StartupBanner.print(app.getPort());
    }

    private static boolean readArgs(String[] args) {
        int i = 0;
        while (i < args.length) {
            String arg = args[i];
            if (arg.matches("\\d+")) {
                port = Integer.parseInt(arg);
                i = i + 1;
                continue;
            }

            if (arg.equals("--test")) {
                turnOffLoginLock();
                i = i + 1;
                continue;
            }

            boolean hasValue = i + 1 < args.length;
            if (!hasValue || !readOption(arg, args[i + 1])) {
                return false;
            }
            i = i + 2;
        }
        return true;
    }

    /** Chỉ dùng lúc tự thử trên máy mình: gõ sai mật khẩu bao nhiêu lần cũng không phải chờ. */
    private static void turnOffLoginLock() {
        Config.maxLoginFails = Integer.MAX_VALUE;
        Log.warn("Chế độ test: đã tắt khóa đăng nhập khi sai nhiều lần");
    }

    private static boolean readOption(String name, String value) {
        switch (name) {
            case "--port":
            case "-p":
                port = Integer.parseInt(value);
                return true;
            case "--data":
                dataDir = Paths.get(value);
                return true;
            case "--web":
                webDir = Paths.get(value);
                return true;
            default:
                return false;
        }
    }
}
