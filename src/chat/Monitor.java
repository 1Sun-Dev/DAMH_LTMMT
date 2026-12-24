package chat;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Trang giám sát mạng: mỗi giây chụp số liệu tầng mạng và gửi cho các kết nối giám sát đã đăng ký.
 *
 * ĐỒNG BỘ LUỒNG: chạy trên luồng riêng "giam-sat" và CHỈ đọc NetStats (ConcurrentHashMap, AtomicLong,
 * biến volatile, khoá riêng của nhật ký frame). Không bao giờ gọi vào ChatService nên không giữ khoá
 * nghiệp vụ -> việc giám sát không làm chậm chat dù có bao nhiêu kết nối.
 * Snapshot chỉ gồm số liệu và header frame; KHÔNG có nội dung tin, mật khẩu hay token.
 */
public final class Monitor {
    private static final int HISTORY = 60; // giữ 60 giây gần nhất cho biểu đồ

    private final NetStats stats;
    private final Set<WebSocketConnection> subscribers = ConcurrentHashMap.newKeySet();
    private final Deque<long[]> history = new ArrayDeque<>(); // {giây, frame vào/s, frame ra/s}; chỉ luồng giam-sat đụng tới
    private final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "giam-sat");
        t.setDaemon(true);
        return t;
    });
    private long lastIn, lastOut, lastTick;

    public Monitor(NetStats stats) {
        this.stats = stats;
        lastTick = System.currentTimeMillis();
        timer.scheduleAtFixedRate(this::tick, 1, 1, TimeUnit.SECONDS);
    }

    public void stop() { timer.shutdownNow(); }

    public void subscribe(WebSocketConnection c) { subscribers.add(c); }

    public void unsubscribe(WebSocketConnection c) { subscribers.remove(c); }

    public int subscriberCount() { return subscribers.size(); }

    private void tick() {
        try {
            long now = System.currentTimeMillis();
            long in = stats.framesIn.get(), out = stats.framesOut.get();
            double secs = Math.max(0.001, (now - lastTick) / 1000.0);
            long fin = Math.round((in - lastIn) / secs), fout = Math.round((out - lastOut) / secs);
            lastIn = in;
            lastOut = out;
            lastTick = now;
            history.addLast(new long[]{now, fin, fout});
            while (history.size() > HISTORY) history.removeFirst();
            if (subscribers.isEmpty()) return; // không ai xem thì chỉ cập nhật lịch sử
            String json = Json.stringify(snapshot(now, fin, fout));
            for (WebSocketConnection c : subscribers) c.send(json); // send() chỉ đẩy vào hàng đợi, không chặn
        } catch (RuntimeException e) {
            Log.error("Lỗi luồng giám sát: " + e);
        }
    }

    private Map<String, Object> snapshot(long now, long fin, long fout) {
        List<Object> conns = new ArrayList<>();
        for (WebSocketConnection c : stats.connections) {
            long rtt = c.rttNanos;
            conns.add(Json.obj("id", c.id, "remote", c.remote, "role", c.label, "since", c.connectedAt,
                    "rttMs", rtt < 0 ? null : rtt / 1_000_000.0,
                    "framesIn", c.framesInCount, "framesOut", c.framesOutCount,
                    "bytesIn", c.bytesInCount, "bytesOut", c.bytesOutCount, "queue", c.queueSize()));
        }
        List<Object> frames = new ArrayList<>();
        for (NetStats.FrameRecord r : stats.recentFrames()) {
            frames.add(Json.obj("ts", r.ts, "conn", r.connId, "dir", r.in ? "in" : "out", "op", r.opcode,
                    "fin", r.fin, "mask", r.masked, "len", r.length));
        }
        List<Object> hist = new ArrayList<>();
        for (long[] h : history) hist.add(Json.obj("t", h[0], "in", h[1], "out", h[2]));
        return Json.obj("type", "monitor", "ts", now,
                "server", Json.obj("connections", stats.connections.size(), "threads", threads.getThreadCount(),
                        "framesInPerSec", fin, "framesOutPerSec", fout,
                        "framesIn", stats.framesIn.get(), "framesOut", stats.framesOut.get(),
                        "bytesIn", stats.bytesIn.get(), "bytesOut", stats.bytesOut.get(),
                        "uptimeSec", (now - stats.startedAt) / 1000, "monitors", subscribers.size()),
                "history", hist, "conns", conns, "frames", frames);
    }
}
