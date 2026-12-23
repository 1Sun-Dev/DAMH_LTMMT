package chat.model;

/** Danh tính gắn với một kết nối sau khi đăng nhập / tham gia (giống req.user bên Express). */
public final class Identity {
    public final boolean agent;
    /** Username nhân viên hoặc mã phiên của khách; null = chưa định danh, chỉ dùng đếm lần đăng nhập sai. */
    public final String id;
    public int loginFails;

    public Identity(boolean agent, String id) { this.agent = agent; this.id = id; }
}
