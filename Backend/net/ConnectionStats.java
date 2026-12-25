package net;

import java.nio.ByteBuffer;

/**
 * Số liệu của MỘT kết nối: đã nhận, đã gửi bao nhiêu, và RTT.
 *
 * RTT là thời gian một gói tin đi tới trình duyệt rồi quay về, giống số ms khi gõ lệnh ping.
 *
 * Mỗi bộ đếm chỉ có một luồng ghi: luồng đọc ghi các số "In", luồng ghi ghi các số "Out".
 * volatile để luồng giám sát luôn đọc được giá trị mới nhất.
 */
public final class ConnectionStats {
    private static final int PING_SIZE = 8;
    private static final long NOT_WAITING = 0;

    public final long connectedAt = System.currentTimeMillis();
    public volatile long framesIn;
    public volatile long framesOut;
    public volatile long bytesIn;
    public volatile long bytesOut;
    /** Tính bằng nano giây. -1 = chưa đo được. */
    public volatile long rttNanos = -1;

    private final long connId;
    /** Giờ đã ghi trong PING đang chờ trả lời. */
    private volatile long waitingPing = NOT_WAITING;

    ConnectionStats(long connId) {
        this.connId = connId;
    }

    // ----- Đếm frame -----

    /** Luồng đọc gọi, sau khi giải mã xong một frame. */
    void received(int opcode, boolean fin, long length, int headerSize) {
        long size = headerSize + length;
        framesIn = framesIn + 1;
        bytesIn = bytesIn + size;

        FrameRecord frame = newRecord(opcode, fin, length);
        frame.incoming = true;
        // Frame không có mask đã bị từ chối từ trước, nên tới đây chắc chắn là có
        frame.masked = true;
        NetStats.add(frame, size);
    }

    /** Luồng ghi gọi, sau khi đã ghi frame ra socket. Đọc lại phần đầu do chính server tạo. */
    void sent(byte[] bytes) {
        framesOut = framesOut + 1;
        bytesOut = bytesOut + bytes.length;

        int opcode = bytes[0] & 0x0F;
        boolean fin = (bytes[0] & 0x80) != 0;
        long length = bytes.length - headerSize(bytes);
        FrameRecord frame = newRecord(opcode, fin, length);
        NetStats.add(frame, bytes.length);
    }

    private FrameRecord newRecord(int opcode, boolean fin, long length) {
        FrameRecord frame = new FrameRecord();
        frame.time = System.currentTimeMillis();
        frame.connId = connId;
        frame.opcode = opcode;
        frame.fin = fin;
        frame.length = length;
        return frame;
    }

    /** Nội dung càng dài thì phần đầu càng tốn thêm byte để ghi độ dài. */
    private static int headerSize(byte[] bytes) {
        int shortLength = bytes[1] & 0x7F;
        if (shortLength < 126) {
            return 2;
        }
        if (shortLength == 126) {
            return 4;
        }
        return 10;
    }

    // ----- Đo RTT -----

    /** Nội dung của PING là giờ gửi. PING mới thay cho PING cũ chưa được trả lời. */
    byte[] newPing() {
        long now = System.nanoTime();
        waitingPing = now;
        return ByteBuffer.allocate(PING_SIZE).putLong(now).array();
    }

    /**
     * RFC 6455 mục 5.5.3 bắt trình duyệt trả PONG với đúng nội dung của PING.
     * Nên RTT = giờ hiện tại - giờ ghi trong PONG. PONG lạ không khớp thì bỏ qua.
     */
    void pong(byte[] payload) {
        long expected = waitingPing;
        if (expected == NOT_WAITING || payload.length != PING_SIZE) {
            return;
        }
        long sentAt = ByteBuffer.wrap(payload).getLong();
        if (sentAt != expected) {
            return;
        }
        waitingPing = NOT_WAITING;
        rttNanos = System.nanoTime() - sentAt;
    }
}
