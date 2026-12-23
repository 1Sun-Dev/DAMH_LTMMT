package entities;

import net.WebSocketConnection;

/** Tài khoản của khách. */
public final class Customer {
    // Lưu xuống file customers.json
    public String username;
    public String name;
    public String passwordHash;
    public String token;
    public long tokenExpiresAt;
    /** Cuộc chat mở gần nhất, có thể còn cuộc khác đang mở ở phòng khác. null = chưa chat lần nào, hoặc đã bấm Thoát. */
    public String sessionId;

    // Chỉ nằm trong RAM
    public WebSocketConnection conn;
}
