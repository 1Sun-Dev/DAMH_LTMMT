package chat;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Điểm khởi động.  java -cp out chat.Main [cổng] [--data thư_mục] [--web thư_mục]
 * Ví dụ: java -cp out chat.Main 9090
 */
public final class Main {
    private Main() {}

    /** Server đang chạy gồm tầng mạng + nghiệp vụ + lưu trữ; dùng chung cho Main và test. */
    public static final class Running {
        public final WebServer web;
        public final ChatService chat;
        public final Store store;
        public final Monitor monitor;
        Running(WebServer w, ChatService c, Store s, Monitor m) { web = w; chat = c; store = s; monitor = m; }

        public void stop() {
            monitor.stop();
            web.stop();
            chat.stop();
            store.flush();
        }
    }

    /** Chu kỳ PING mặc định (để đo RTT và phát hiện mất kết nối). */
    public static final long DEFAULT_PING_MS = 5_000;

    public static Running start(int port, Path dataDir, Path webDir, long agentGraceMs) throws Exception {
        return start(port, dataDir, webDir, agentGraceMs, DEFAULT_PING_MS);
    }

    public static Running start(int port, Path dataDir, Path webDir, long agentGraceMs, long pingMs) throws Exception {
        Store store = new Store(dataDir);
        ChatService chat = new ChatService(store, agentGraceMs);
        WebServer web = new WebServer(port, webDir, chat, pingMs);
        Monitor monitor = new Monitor(web.stats());
        chat.setMonitor(monitor);
        web.start();
        return new Running(web, chat, store, monitor);
    }

    /** Nhận diện card mạng ảo: Docker, máy ảo, VPN... (không phải card Wi-Fi/Ethernet thật). */
    static boolean isVirtual(NetworkInterface ni) throws java.net.SocketException {
        if (ni.isVirtual() || ni.isPointToPoint()) return true;
        String n = (ni.getName() + " " + ni.getDisplayName()).toLowerCase(Locale.ROOT);
        for (String k : new String[]{"docker", "br-", "veth", "virbr", "vmnet", "vbox", "virtualbox", "vmware",
                "hyper-v", "vethernet", "wsl", "tun", "tap", "wg", "warp", "tailscale", "zerotier", "utun", "loopback"})
            if (n.contains(k)) return true;
        return false;
    }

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
        Running r = start(port, data, web, 30_000);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            Log.info("Đang tắt server, lưu dữ liệu...");
            r.stop();
        }, "tat-server"));

        int p = r.web.getPort();
        System.out.println();
        System.out.println("=== HỆ THỐNG CHAT HỖ TRỢ KHÁCH HÀNG ===");
        System.out.println("  Khách hàng : http://localhost:" + p + "/");
        System.out.println("  Nhân viên  : http://localhost:" + p + "/agent.html");
        System.out.println("  Giám sát   : http://localhost:" + p + "/monitor.html");
        // Địa chỉ để MÁY KHÁC trong LAN truy cập: bỏ card ảo (Docker, VPN, máy ảo) để không đưa nhầm IP
        List<String> lan = new ArrayList<>(), virt = new ArrayList<>();
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!ni.isUp() || ni.isLoopback()) continue;
            for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                if (!(addr instanceof Inet4Address)) continue;
                String line = addr.getHostAddress() + "   (" + ni.getDisplayName() + ")";
                if (isVirtual(ni) || !addr.isSiteLocalAddress()) virt.add(line); else lan.add(line);
            }
        }
        for (String ip : lan) {
            String host = ip.substring(0, ip.indexOf(' '));
            System.out.println("  Máy khác trong LAN:");
            System.out.println("     Khách hàng : http://" + host + ":" + p + "/");
            System.out.println("     Nhân viên  : http://" + host + ":" + p + "/agent.html" + ip.substring(ip.indexOf(' ')));
            System.out.println("     Giám sát   : http://" + host + ":" + p + "/monitor.html");
        }
        if (lan.isEmpty()) System.out.println("  (!) Không tìm thấy IP LAN - hãy kết nối Wi-Fi/LAN rồi chạy lại.");
        for (String v : virt) System.out.println("  (card ảo, máy khác KHÔNG dùng được: " + v + ")");
        System.out.println("  Nhấn Ctrl+C để dừng.");
        System.out.println();
    }
}
