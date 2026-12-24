package chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Số liệu tầng mạng dùng chung cho cả server (một đối tượng cho mỗi WebServer).
 *
 * ĐỒNG BỘ LUỒNG: lớp này KHÔNG dùng khoá của ChatService.
 *  - Danh sách kết nối: ConcurrentHashMap (duyệt được trong khi luồng khác thêm/xoá).
 *  - Bộ đếm tổng: AtomicLong (nhiều luồng đọc/ghi cùng tăng).
 *  - Nhật ký 100 frame gần nhất: mảng vòng, bảo vệ bằng khoá riêng frameLock, giữ khoá rất ngắn.
 * Nhờ vậy luồng giám sát thu thập số liệu mà không bao giờ làm chậm nghiệp vụ chat.
 */
public final class NetStats {
    public static final int FRAME_LOG_SIZE = 100;

    final Set<WebSocketConnection> connections = ConcurrentHashMap.newKeySet();
    final AtomicLong framesIn = new AtomicLong(), framesOut = new AtomicLong();
    final AtomicLong bytesIn = new AtomicLong(), bytesOut = new AtomicLong();
    final long startedAt = System.currentTimeMillis();

    /** Một dòng nhật ký frame: chỉ phần header, KHÔNG có nội dung payload. */
    static final class FrameRecord {
        final long ts, connId;
        final boolean in, fin, masked;
        final int opcode;
        final long length;

        FrameRecord(long connId, boolean in, int opcode, boolean fin, boolean masked, long length) {
            this.ts = System.currentTimeMillis();
            this.connId = connId;
            this.in = in;
            this.opcode = opcode;
            this.fin = fin;
            this.masked = masked;
            this.length = length;
        }
    }

    private final Object frameLock = new Object();
    private final FrameRecord[] ring = new FrameRecord[FRAME_LOG_SIZE];
    private int ringNext = 0, ringCount = 0;

    /** Gọi từ luồng ĐỌC của kết nối sau khi giải mã xong một frame. */
    void frameIn(WebSocketConnection c, int opcode, boolean fin, boolean masked, long payloadLen, long wireLen) {
        framesIn.incrementAndGet();
        bytesIn.addAndGet(wireLen);
        log(new FrameRecord(c.id, true, opcode, fin, masked, payloadLen));
    }

    /** Gọi từ luồng GHI của kết nối sau khi đã ghi frame ra socket. */
    void frameOut(WebSocketConnection c, int opcode, boolean fin, long payloadLen, long wireLen) {
        framesOut.incrementAndGet();
        bytesOut.addAndGet(wireLen);
        log(new FrameRecord(c.id, false, opcode, fin, false, payloadLen));
    }

    private void log(FrameRecord r) {
        synchronized (frameLock) {
            ring[ringNext] = r;
            ringNext = (ringNext + 1) % FRAME_LOG_SIZE;
            if (ringCount < FRAME_LOG_SIZE) ringCount++;
        }
    }

    /** Sao chép nhật ký frame, mới nhất trước. */
    List<FrameRecord> recentFrames() {
        List<FrameRecord> out = new ArrayList<>(FRAME_LOG_SIZE);
        synchronized (frameLock) {
            for (int k = 1; k <= ringCount; k++) out.add(ring[(ringNext - k + FRAME_LOG_SIZE) % FRAME_LOG_SIZE]);
        }
        return out;
    }
}
