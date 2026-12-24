package chat;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Một kết nối WebSocket (RFC 6455) sau khi bắt tay xong.
 *
 * Mô hình luồng:
 *  - Luồng ĐỌC: chính là luồng đã accept/bắt tay, chạy readLoop() giải mã frame.
 *  - Luồng GHI: luồng riêng, lấy frame từ hàng đợi sendQueue rồi ghi ra socket.
 * Nhờ vậy, khi server gửi tin cho client này chỉ cần đẩy vào hàng đợi (không chặn).
 * Nếu client mạng chậm thì chỉ luồng ghi của chính nó bị chặn, các client khác không ảnh hưởng.
 */
public final class WebSocketConnection {

    /** Giới hạn kích thước 1 frame và 1 message (sau khi ghép phân mảnh). */
    public static final int MAX_FRAME = 64 * 1024;
    public static final int MAX_MESSAGE = 64 * 1024;
    /** Số frame tối đa chờ gửi. Vượt quá nghĩa là client quá chậm -> ngắt. */
    private static final int SEND_QUEUE_CAPACITY = 1000;

    // Opcode theo RFC 6455 mục 5.2
    private static final int OP_CONT = 0x0, OP_TEXT = 0x1, OP_BINARY = 0x2,
            OP_CLOSE = 0x8, OP_PING = 0x9, OP_PONG = 0xA;

    private static final byte[] POISON = new byte[0]; // tín hiệu dừng luồng ghi
    private static final AtomicLong ID_GEN = new AtomicLong();

    /** Bên nghiệp vụ nhận sự kiện từ kết nối. */
    public interface Handler {
        void onOpen(WebSocketConnection c);
        void onText(WebSocketConnection c, String text);
        void onClose(WebSocketConnection c);
    }

    public final long id = ID_GEN.incrementAndGet();
    public final String remote;
    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;
    private final Handler handler;
    private final BlockingQueue<byte[]> sendQueue = new LinkedBlockingQueue<>(SEND_QUEUE_CAPACITY);
    private final AtomicBoolean closing = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);

    /** Thời điểm cuối cùng nhận được dữ liệu (frame bất kỳ, kể cả pong). volatile vì luồng heartbeat đọc. */
    volatile long lastSeen = System.currentTimeMillis();
    /** Danh tính gắn với kết nối (khách hay nhân viên) - do ChatService quản lý. */
    public volatile Object attachment;

    // ---------- Số liệu cho trang giám sát ----------
    // Mỗi bộ đếm chỉ có MỘT luồng ghi (luồng đọc ghi *In, luồng ghi ghi *Out) nên không cần khoá;
    // volatile để luồng giám sát đọc được giá trị mới nhất.
    public final long connectedAt = System.currentTimeMillis();
    private final NetStats stats;
    volatile long framesInCount, bytesInCount, framesOutCount, bytesOutCount;
    /** Vai trò hiển thị trên trang giám sát ("khách", "nhân viên nv1"...). KHÔNG chứa token. */
    public volatile String label = "chưa định danh";
    /** nanoTime đã gửi trong PING đang chờ PONG; NO_PING nếu không có PING nào đang chờ. */
    private static final long NO_PING = Long.MIN_VALUE;
    private volatile long pendingPing = NO_PING;
    /** RTT đo được gần nhất (nano giây), -1 nếu chưa đo được. */
    volatile long rttNanos = -1;

    WebSocketConnection(Socket socket, InputStream in, OutputStream out, Handler handler, NetStats stats) {
        this.socket = socket;
        this.in = in;
        this.out = out;
        this.handler = handler;
        this.stats = stats;
        this.remote = socket.getRemoteSocketAddress().toString();
    }

    /** Chạy trên luồng của kết nối: khởi động luồng ghi rồi vòng lặp đọc tới khi đóng. */
    void run() {
        Thread writer = new Thread(this::writeLoop, "ws-ghi-" + id);
        writer.setDaemon(true);
        writer.start();
        try {
            handler.onOpen(this);
            readLoop();
        } catch (EOFException e) {
            Log.info("WS#" + id + " client đóng TCP đột ngột");
        } catch (IOException e) {
            if (!closing.get()) Log.info("WS#" + id + " lỗi đọc: " + e.getMessage());
        } catch (RuntimeException e) {
            Log.error("WS#" + id + " lỗi xử lý: " + e);
        } finally {
            shutdown();
            handler.onClose(this);
            Log.info("WS#" + id + " ĐÃ NGẮT " + remote);
        }
    }

    // ===================== ĐỌC & GIẢI MÃ FRAME =====================
    /*
     * Cấu trúc frame (RFC 6455 mục 5.2):
     *  byte 0: FIN(1) RSV1-3(3) OPCODE(4)
     *  byte 1: MASK(1) LEN(7)    LEN = 0..125 là độ dài thật
     *                            LEN = 126 -> 2 byte tiếp theo là độ dài (16 bit)
     *                            LEN = 127 -> 8 byte tiếp theo là độ dài (64 bit)
     *  4 byte masking key (client -> server BẮT BUỘC có mask)
     *  payload: byte thứ i được XOR với key[i % 4]
     */
    private void readLoop() throws IOException {
        ByteArrayOutputStream fragments = null; // đang ghép message bị phân mảnh
        int fragmentOpcode = 0;

        while (true) {
            int b0 = in.read();
            if (b0 < 0) throw new EOFException();
            int b1 = readByte();

            boolean fin = (b0 & 0x80) != 0;
            int rsv = b0 & 0x70;
            int opcode = b0 & 0x0F;
            boolean masked = (b1 & 0x80) != 0;
            long len = b1 & 0x7F;

            if (rsv != 0) { protocolError(1002, "RSV phải bằng 0 (không hỗ trợ extension)"); return; }
            if (!masked) { protocolError(1002, "Frame từ client phải có mask"); return; }

            int headerLen = 2 + 4; // 2 byte đầu + 4 byte mask
            if (len == 126) {
                headerLen += 2;
                len = (readByte() << 8) | readByte();               // 16 bit không dấu
            } else if (len == 127) {
                headerLen += 8;
                len = 0;
                for (int k = 0; k < 8; k++) len = (len << 8) | readByte(); // 64 bit
                if (len < 0) { protocolError(1002, "Độ dài 64 bit không hợp lệ"); return; }
            }

            boolean control = (opcode & 0x8) != 0;
            if (control && (len > 125 || !fin)) { protocolError(1002, "Control frame sai quy cách"); return; }
            // Kiểm tra giới hạn TRƯỚC khi cấp phát bộ nhớ -> chống client gửi độ dài khổng lồ
            if (len > MAX_FRAME) { protocolError(1009, "Frame quá lớn (" + len + " byte)"); return; }

            byte[] mask = readFully(4);
            byte[] payload = readFully((int) len);
            for (int k = 0; k < payload.length; k++) payload[k] ^= mask[k & 3]; // bỏ mask

            lastSeen = System.currentTimeMillis();
            framesInCount++;
            bytesInCount += headerLen + len;
            stats.frameIn(this, opcode, fin, masked, len, headerLen + len);

            switch (opcode) {
                case OP_TEXT:
                case OP_BINARY:
                    if (fragments != null) { protocolError(1002, "Frame mới khi đang phân mảnh"); return; }
                    if (fin) {
                        if (!deliver(opcode, payload)) return;
                    } else { // bắt đầu chuỗi phân mảnh
                        fragments = new ByteArrayOutputStream();
                        fragments.write(payload);
                        fragmentOpcode = opcode;
                    }
                    break;
                case OP_CONT:
                    if (fragments == null) { protocolError(1002, "Continuation không có frame đầu"); return; }
                    if (fragments.size() + payload.length > MAX_MESSAGE) { protocolError(1009, "Message quá lớn"); return; }
                    fragments.write(payload);
                    if (fin) {
                        byte[] whole = fragments.toByteArray();
                        fragments = null;
                        if (!deliver(fragmentOpcode, whole)) return;
                    }
                    break;
                case OP_PING: // control frame có thể chen giữa các phân mảnh
                    enqueue(frame(OP_PONG, payload));
                    break;
                case OP_PONG:
                    onPong(payload);
                    break;
                case OP_CLOSE: {
                    int code = payload.length >= 2 ? ((payload[0] & 0xFF) << 8) | (payload[1] & 0xFF) : 1005;
                    Log.info("WS#" + id + " nhận CLOSE code=" + code);
                    // Đáp lại close rồi đóng (nếu chưa tự gửi close trước đó)
                    close(code == 1005 ? 1000 : code, "");
                    return;
                }
                default:
                    protocolError(1002, "Opcode không hỗ trợ: " + opcode);
                    return;
            }
        }
    }

    /**
     * ĐO RTT: PING của server mang 8 byte = System.nanoTime() lúc gửi. Client phải trả PONG
     * với đúng payload đó (RFC 6455 mục 5.5.3) -> RTT = nanoTime() hiện tại - giá trị trong payload.
     * Chỉ chấp nhận PONG khớp PING đang chờ; PONG lạ (tự phát, payload khác, PING cũ) bị bỏ qua.
     */
    private void onPong(byte[] payload) {
        long expected = pendingPing;
        if (expected == NO_PING || payload.length != 8) return;
        long sent = ByteBuffer.wrap(payload).getLong();
        if (sent != expected) return;
        pendingPing = NO_PING;
        rttNanos = System.nanoTime() - sent;
    }

    /** Giao message hoàn chỉnh cho nghiệp vụ. Trả về false nếu phải đóng kết nối. */
    private boolean deliver(int opcode, byte[] data) {
        if (opcode == OP_BINARY) { protocolError(1003, "Chỉ hỗ trợ tin nhắn dạng text"); return false; }
        String text;
        try { // giải mã UTF-8 nghiêm ngặt: chuỗi byte sai -> đóng với mã 1007
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data)).toString();
        } catch (CharacterCodingException e) {
            protocolError(1007, "Dữ liệu không phải UTF-8 hợp lệ");
            return false;
        }
        handler.onText(this, text);
        return true;
    }

    private void protocolError(int code, String reason) {
        Log.warn("WS#" + id + " vi phạm giao thức -> đóng " + code + ": " + reason);
        close(code, reason);
    }

    private int readByte() throws IOException {
        int b = in.read();
        if (b < 0) throw new EOFException();
        return b;
    }

    private byte[] readFully(int n) throws IOException {
        byte[] buf = new byte[n];
        int off = 0;
        while (off < n) {
            int r = in.read(buf, off, n - off);
            if (r < 0) throw new EOFException();
            off += r;
        }
        return buf;
    }

    // ===================== GỬI =====================

    /** Gửi tin text. An toàn khi gọi từ bất kỳ luồng nào, KHÔNG chặn. */
    public void send(String text) {
        enqueue(frame(OP_TEXT, text.getBytes(StandardCharsets.UTF_8)));
    }

    /** Gửi PING mang nanoTime (gọi từ luồng heartbeat). PING mới thay thế PING cũ chưa được trả lời. */
    void ping() {
        long now = System.nanoTime();
        if (now == NO_PING) now++;
        pendingPing = now;
        enqueue(frame(OP_PING, ByteBuffer.allocate(8).putLong(now).array()));
    }

    public int queueSize() { return sendQueue.size(); }

    private void enqueue(byte[] f) {
        if (closing.get()) return;
        // offer() không chặn: hàng đợi đầy = client không đọc kịp -> ngắt client đó
        if (!sendQueue.offer(f)) {
            Log.warn("WS#" + id + " hàng đợi gửi đầy (client quá chậm) -> ngắt");
            abort();
        }
    }

    /** Luồng ghi: lấy frame từ hàng đợi và ghi ra socket theo đúng thứ tự. */
    private void writeLoop() {
        try {
            while (true) {
                byte[] f = sendQueue.take();
                if (f == POISON) break;
                out.write(f);
                out.flush();
                recordOut(f);
            }
        } catch (IOException | InterruptedException e) {
            // socket đã đóng: kết thúc luồng ghi
        } finally {
            closeSocket();
        }
    }

    /** Ghi số liệu frame vừa gửi: đọc lại header do chính server tạo. */
    private void recordOut(byte[] f) {
        int len7 = f[1] & 0x7F;
        int headerLen = len7 < 126 ? 2 : (len7 == 126 ? 4 : 10);
        framesOutCount++;
        bytesOutCount += f.length;
        stats.frameOut(this, f[0] & 0x0F, (f[0] & 0x80) != 0, f.length - headerLen, f.length);
    }

    /** Đóng lịch sự: gửi close frame (code + lý do), sau đó luồng ghi đóng socket. */
    public void close(int code, String reason) {
        if (!closing.compareAndSet(false, true)) return;
        byte[] r = reason.getBytes(StandardCharsets.UTF_8);
        if (r.length > 123) r = java.util.Arrays.copyOf(r, 123);
        byte[] p = new byte[2 + r.length];
        p[0] = (byte) (code >> 8);
        p[1] = (byte) code;
        System.arraycopy(r, 0, p, 2, r.length);
        // close frame và POISON vào cuối hàng đợi -> các tin trước đó vẫn được gửi đi
        if (!sendQueue.offer(frame(OP_CLOSE, p)) || !sendQueue.offer(POISON)) closeSocket();
    }

    /** Đóng ngay lập tức (không gửi close frame), dùng khi mất kết nối/timeout. */
    public void abort() {
        closing.set(true);
        closeSocket();
    }

    private void shutdown() {
        closing.set(true);
        sendQueue.offer(POISON);
        // Cho luồng ghi chút thời gian gửi nốt close frame rồi mới đóng hẳn
        new Thread(() -> {
            try { Thread.sleep(500); } catch (InterruptedException ignored) {}
            closeSocket();
        }, "ws-dong-" + id).start();
    }

    private void closeSocket() {
        if (closed.compareAndSet(false, true)) {
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    public boolean isOpen() { return !closing.get(); }

    /** Đóng gói frame server -> client (server KHÔNG mask). */
    static byte[] frame(int opcode, byte[] payload) {
        int n = payload.length;
        int headerLen = n < 126 ? 2 : (n <= 0xFFFF ? 4 : 10);
        byte[] f = new byte[headerLen + n];
        f[0] = (byte) (0x80 | opcode); // FIN = 1
        if (n < 126) {
            f[1] = (byte) n;
        } else if (n <= 0xFFFF) {
            f[1] = 126;
            f[2] = (byte) (n >> 8);
            f[3] = (byte) n;
        } else {
            f[1] = 127;
            long len = n;
            for (int k = 0; k < 8; k++) f[2 + k] = (byte) (len >> (8 * (7 - k)));
        }
        System.arraycopy(payload, 0, f, headerLen, n);
        return f;
    }
}
