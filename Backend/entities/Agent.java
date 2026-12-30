package entities;

import net.WebSocketConnection;
import java.util.ArrayList;
import java.util.List;

/** Một tài khoản đăng nhập: nhân viên hoặc quản lý. */
public final class Agent {
    // Lưu ở bảng agents
    public String username;
    public String name;
    /** Không bắt buộc, "" = chưa nhập. Chỉ quản lý thấy. */
    public String phone = "";
    public String email = "";
    /** Mã file ảnh đại diện trong bảng media. null = chưa có. */
    public String avatar;
    public String passwordHash;
    public Role role;
    /** Mã phòng ban. Quản lý thì null vì thấy mọi phòng. */
    public String department;
    public boolean disabled;
    /** Máy tự giao tối đa bao nhiêu khách. Quản lý chỉnh được. */
    public int maxSessions;
    /** Quản lý vừa đặt lại mật khẩu: phải tự đổi mật khẩu mới rồi mới được làm việc. */
    public boolean mustChangePassword;

    // Chỉ nằm trong RAM
    public String token;
    public WebSocketConnection conn;
    public boolean online;
    /** Đang tạm nghỉ: vẫn chat với khách cũ nhưng không nhận khách mới. */
    public boolean paused;
    public long disconnectedAt;
    /** Lần gần nhất nhắn tin hoặc nhận khách. Càng cũ thì càng rảnh lâu. 0 = từ lúc bật server chưa làm gì. */
    public long lastActiveAt;
    /** Quản lý đang mở xem cuộc chat nào. null = không xem cuộc nào. */
    public String watchingId;
    /** Mã các phiên đang phụ trách. */
    public final List<String> sessionIds = new ArrayList<>();
    public int ratingSum;
    public int ratingCount;
}
