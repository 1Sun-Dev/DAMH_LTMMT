package net;

/** Mã lệnh (opcode) và cách đóng gói frame WebSocket theo RFC 6455 mục 5.2. */
final class WebSocketFrame {
    static final int OP_CONT = 0x0, OP_TEXT = 0x1, OP_BINARY = 0x2,
            OP_CLOSE = 0x8, OP_PING = 0x9, OP_PONG = 0xA;

    private WebSocketFrame() {}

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
            for (int k = 0; k < 8; k++) {
                f[2 + k] = (byte) (len >> (8 * (7 - k)));
            }
        }
        System.arraycopy(payload, 0, f, headerLen, n);
        return f;
    }
}
