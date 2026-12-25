package net;

/** Một dòng nhật ký frame. Chỉ có phần đầu của frame, KHÔNG có nội dung tin nhắn. */
public final class FrameRecord {
    public long time;
    /** Mã của kết nối đã gửi hoặc nhận frame này. */
    public long connId;
    /** true = trình duyệt gửi lên, false = server gửi xuống. */
    public boolean incoming;
    public int opcode;
    public boolean fin;
    public boolean masked;
    /** Độ dài nội dung, tính bằng byte. */
    public long length;
}
