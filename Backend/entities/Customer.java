package entities;

import net.WebSocketConnection;

/** Tài khoản của khách. */
public final class Customer {
    // Lưu ở bảng customers
    public String username;
    public String name;
    /** Không bắt buộc, "" = chưa nhập. Nhân viên đang chat với khách và quản lý thấy được, để gọi lại. */
    public String phone = "";
    public String email = "";
    /** Mã file ảnh đại diện trong bảng media. null = chưa có, giao diện hiện chữ cái đầu. */
    public String avatar;
    public String passwordHash;
    public String token;
    public long tokenExpiresAt;
    /** Cuộc chat mở gần nhất, có thể còn cuộc khác đang mở ở phòng khác. null = chưa chat lần nào, hoặc đã bấm Thoát. */
    public String sessionId;

    // Chỉ nằm trong RAM
    public WebSocketConnection conn;
}
