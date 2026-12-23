package utils;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** In ra console các địa chỉ truy cập khi server khởi động. */
public final class StartupBanner {
    private StartupBanner() {}

    public static void print(int p) throws SocketException {
        System.out.println();
        System.out.println("=== HỆ THỐNG CHAT HỖ TRỢ KHÁCH HÀNG ===");
        System.out.println("  Khách hàng : http://localhost:" + p + "/");
        System.out.println("  Nhân viên  : http://localhost:" + p + "/agent");
        // Địa chỉ để MÁY KHÁC trong LAN truy cập: bỏ card ảo (Docker, VPN, máy ảo) để không đưa nhầm IP
        List<String> lan = new ArrayList<>(), virt = new ArrayList<>();
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!ni.isUp() || ni.isLoopback()) {
                continue;
            }
            for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                if (!(addr instanceof Inet4Address)) {
                    continue;
                }
                String line = addr.getHostAddress() + "   (" + ni.getDisplayName() + ")";
                if (isVirtual(ni) || !addr.isSiteLocalAddress()) {
                    virt.add(line);
                } else {
                    lan.add(line);
                }
            }
        }
        for (String ip : lan) {
            String host = ip.substring(0, ip.indexOf(' '));
            System.out.println("  Máy khác trong LAN:");
            System.out.println("     Khách hàng : http://" + host + ":" + p + "/");
            System.out.println("     Nhân viên  : http://" + host + ":" + p + "/agent" + ip.substring(ip.indexOf(' ')));
        }
        if (lan.isEmpty()) {
            System.out.println("  (!) Không tìm thấy IP LAN - hãy kết nối Wi-Fi/LAN rồi chạy lại.");
        }
        for (String v : virt) {
            System.out.println("  (card ảo, máy khác KHÔNG dùng được: " + v + ")");
        }
        System.out.println("  Nhấn Ctrl+C để dừng.");
        System.out.println();
    }

    /** Nhận diện card mạng ảo: Docker, máy ảo, VPN... (không phải card Wi-Fi/Ethernet thật). */
    private static boolean isVirtual(NetworkInterface ni) throws SocketException {
        if (ni.isVirtual() || ni.isPointToPoint()) {
            return true;
        }
        String n = (ni.getName() + " " + ni.getDisplayName()).toLowerCase(Locale.ROOT);
        for (String k : new String[]{"docker", "br-", "veth", "virbr", "vmnet", "vbox", "virtualbox", "vmware",
                "hyper-v", "vethernet", "wsl", "tun", "tap", "wg", "warp", "tailscale", "zerotier", "utun", "loopback"})
            if (n.contains(k)) {
                return true;
            }
        return false;
    }
}
