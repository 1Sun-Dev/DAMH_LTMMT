package net;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Số liệu mạng của cả server: đang có những kết nối nào, đã qua lại bao nhiêu frame.
 *
 * Nhiều luồng cùng ghi vào đây nên dùng các kiểu tự an toàn (ConcurrentHashMap, AtomicLong).
 * Cố ý KHÔNG dùng Database.LOCK, để việc giám sát không bao giờ làm chậm việc chat.
 */
public final class NetStats {
    private static final int MAX_FRAMES = 100;

    private static final Set<WebSocketConnection> connections = ConcurrentHashMap.newKeySet();
    private static final AtomicLong framesIn = new AtomicLong();
    private static final AtomicLong framesOut = new AtomicLong();
    private static final AtomicLong bytesIn = new AtomicLong();
    private static final AtomicLong bytesOut = new AtomicLong();
    private static volatile long startedAt = System.currentTimeMillis();

    /** 100 frame gần nhất, mới nhất đứng đầu. Ai đụng vào cũng phải giữ khóa của chính nó. */
    private static final Deque<FrameRecord> frames = new ArrayDeque<>();

    private NetStats() {}

    public static void reset() {
        connections.clear();
        framesIn.set(0);
        framesOut.set(0);
        bytesIn.set(0);
        bytesOut.set(0);
        startedAt = System.currentTimeMillis();
        synchronized (frames) {
            frames.clear();
        }
    }

    // ----- Tầng mạng ghi vào -----

    static void opened(WebSocketConnection conn) {
        connections.add(conn);
    }

    static void closed(WebSocketConnection conn) {
        connections.remove(conn);
    }

    /** size là số byte thật đi trên đường truyền, gồm cả phần đầu của frame. */
    static void add(FrameRecord frame, long size) {
        if (frame.incoming) {
            framesIn.incrementAndGet();
            bytesIn.addAndGet(size);
        } else {
            framesOut.incrementAndGet();
            bytesOut.addAndGet(size);
        }
        remember(frame);
    }

    private static void remember(FrameRecord frame) {
        synchronized (frames) {
            frames.addFirst(frame);
            if (frames.size() > MAX_FRAMES) {
                frames.removeLast();
            }
        }
    }

    // ----- Trang giám sát đọc ra -----

    public static List<WebSocketConnection> connections() {
        return new ArrayList<>(connections);
    }

    public static List<FrameRecord> recentFrames() {
        synchronized (frames) {
            return new ArrayList<>(frames);
        }
    }

    public static long framesIn() {
        return framesIn.get();
    }

    public static long framesOut() {
        return framesOut.get();
    }

    public static long bytesIn() {
        return bytesIn.get();
    }

    public static long bytesOut() {
        return bytesOut.get();
    }

    public static long startedAt() {
        return startedAt;
    }
}
