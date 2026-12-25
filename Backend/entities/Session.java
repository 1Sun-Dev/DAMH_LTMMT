package entities;

import net.WebSocketConnection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Một phiên chat của khách, kèm toàn bộ tin nhắn. */
public final class Session {
    // Lưu xuống file sessions/<id>.json
    public String id;
    /** Username của khách. null = phiên từ bản cũ, lúc khách chưa có tài khoản. */
    public String customer;
    public String customerName;
    public String issue;
    public String department;
    /** Username nhân viên phụ trách. null = chưa có ai. */
    public String agent;
    public SessionStatus status = SessionStatus.WAITING;
    /** null = phiên chưa kết thúc. */
    public EndReason endReason;
    public long createdAt;
    public long endedAt;
    public int rating;
    public String ratingComment = "";
    /** Mỗi phía đã đọc tới tin số mấy. 0 = chưa đọc tin nào. */
    public long seenByCustomer;
    public long seenByAgent;
    public final List<Map<String, Object>> messages = new ArrayList<>();

    // Chỉ nằm trong RAM
    public long lastMessageId;
    /** Mã tin do client đặt, để bỏ qua tin gửi trùng. */
    public final Set<String> cids = new HashSet<>();
    public WebSocketConnection customerConn;
    /** Lúc khách mất kết nối, để biết khách đã bỏ hàng đợi chưa. */
    public long customerLeftAt;
    /** Lúc có tin nhắn gần nhất, để biết cuộc chat đã im lặng bao lâu. */
    public long lastMessageAt;
}
