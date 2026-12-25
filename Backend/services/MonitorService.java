package services;

import entities.Role;
import entities.User;
import java.lang.management.ManagementFactory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.ConnectionStats;
import net.FrameRecord;
import net.NetStats;
import net.WebSocketConnection;
import utils.Json;

/**
 * Giám sát mạng cho quản lý: mỗi giây chụp số liệu một lần rồi gửi cho ai đang mở xem.
 * Chỉ đọc NetStats, không đụng dữ liệu chat, nên chạy mà không cần giữ Database.LOCK.
 * Không gửi nội dung tin nhắn, mật khẩu hay token.
 */
public final class MonitorService {
    /** Biểu đồ vẽ 60 giây gần nhất. */
    private static final int HISTORY_SIZE = 60;
    private static final double NANOS_PER_MS = 1_000_000.0;

    private static final Set<WebSocketConnection> watchers = ConcurrentHashMap.newKeySet();

    // Các biến dưới chỉ có luồng "giam-sat" đụng tới
    private static final Deque<Map<String, Object>> history = new ArrayDeque<>();
    private static long lastFramesIn;
    private static long lastFramesOut;
    private static long lastTime;

    private MonitorService() {}

    public static void reset() {
        watchers.clear();
        history.clear();
        lastFramesIn = 0;
        lastFramesOut = 0;
        lastTime = System.currentTimeMillis();
    }

    public static void start(WebSocketConnection conn) {
        watchers.add(conn);
    }

    public static void stop(WebSocketConnection conn) {
        watchers.remove(conn);
    }

    /** MonitorJob gọi mỗi giây. */
    public static void tick() {
        measureSpeed();
        watchers.removeIf(conn -> !canWatch(conn));
        // Không ai xem thì khỏi dựng số liệu, chỉ cần giữ lịch sử cho biểu đồ
        if (watchers.isEmpty()) {
            return;
        }

        String text = Json.stringify(snapshot());
        for (WebSocketConnection conn : watchers) {
            conn.send(text);
        }
    }

    /** Đã đóng trang, đã đăng xuất, hoặc không còn là quản lý thì thôi gửi. */
    private static boolean canWatch(WebSocketConnection conn) {
        User user = conn.user;
        if (user == null) {
            return false;
        }
        return conn.isOpen() && user.role == Role.MANAGER;
    }

    /** Tốc độ = số frame tăng thêm chia cho số giây đã trôi qua. */
    private static void measureSpeed() {
        long now = System.currentTimeMillis();
        long framesIn = NetStats.framesIn();
        long framesOut = NetStats.framesOut();
        double seconds = Math.max(0.001, (now - lastTime) / 1000.0);

        Map<String, Object> point = new LinkedHashMap<>();
        point.put("ts", now);
        point.put("in", Math.round((framesIn - lastFramesIn) / seconds));
        point.put("out", Math.round((framesOut - lastFramesOut) / seconds));
        history.addLast(point);
        if (history.size() > HISTORY_SIZE) {
            history.removeFirst();
        }

        lastFramesIn = framesIn;
        lastFramesOut = framesOut;
        lastTime = now;
    }

    // ----- Dựng số liệu gửi đi -----

    private static Map<String, Object> snapshot() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("type", "monitor");
        view.put("ts", lastTime);
        view.put("server", serverView());
        view.put("history", new ArrayList<>(history));
        view.put("connections", connectionViews());
        view.put("frames", frameViews());
        return view;
    }

    private static Map<String, Object> serverView() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("connections", NetStats.connections().size());
        view.put("threads", ManagementFactory.getThreadMXBean().getThreadCount());
        view.put("bytesIn", NetStats.bytesIn());
        view.put("bytesOut", NetStats.bytesOut());
        view.put("startedAt", NetStats.startedAt());
        return view;
    }

    private static List<Object> connectionViews() {
        List<Object> rows = new ArrayList<>();
        for (WebSocketConnection conn : NetStats.connections()) {
            rows.add(connectionView(conn));
        }
        return rows;
    }

    private static Map<String, Object> connectionView(WebSocketConnection conn) {
        User user = conn.user;
        ConnectionStats stats = conn.stats;

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", conn.id);
        row.put("remote", conn.ip + ":" + conn.port);
        row.put("role", user == null ? null : user.role.name().toLowerCase());
        row.put("username", user == null ? null : user.id);
        row.put("since", stats.connectedAt);
        row.put("rttMs", rttMs(stats));
        row.put("framesIn", stats.framesIn);
        row.put("framesOut", stats.framesOut);
        row.put("bytesIn", stats.bytesIn);
        row.put("bytesOut", stats.bytesOut);
        row.put("queue", conn.queueSize());
        return row;
    }

    /** null = chưa đo được. */
    private static Double rttMs(ConnectionStats stats) {
        long nanos = stats.rttNanos;
        if (nanos < 0) {
            return null;
        }
        return nanos / NANOS_PER_MS;
    }

    private static List<Object> frameViews() {
        List<Object> rows = new ArrayList<>();
        for (FrameRecord frame : NetStats.recentFrames()) {
            rows.add(frameView(frame));
        }
        return rows;
    }

    private static Map<String, Object> frameView(FrameRecord frame) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("ts", frame.time);
        row.put("conn", frame.connId);
        row.put("incoming", frame.incoming);
        row.put("opcode", frame.opcode);
        row.put("fin", frame.fin);
        row.put("masked", frame.masked);
        row.put("length", frame.length);
        return row;
    }
}
