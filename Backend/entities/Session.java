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
    /** Bắt đầu đứng chờ từ lúc nào. Bị trả về hàng đợi thì tính lại từ lúc đó. */
    public long waitingSince;
    /** Lần đầu được nhân viên nhận, để báo cáo tính thời gian chờ. 0 = chưa ai nhận. */
    public long acceptedAt;
    public int rating;
    public String ratingComment = "";
    /** Mỗi phía đã đọc tới tin số mấy. 0 = chưa đọc tin nào. */
    public long seenByCustomer;
    public long seenByAgent;
    /** Tin đang ghim. 0 = không ghim. */
    public long pinnedId;
    /** Nhân viên hiện tại nhận khách sau tin số mấy. Tin trước đó là của người khác nên không được thu hồi. */
    public long agentSince;
    /** Số lần nhân viên bị nhắc vì để khách chờ trả lời quá lâu, để báo cáo. */
    public int reminders;
    public final List<Map<String, Object>> messages = new ArrayList<>();
    /**
     * Tin nội bộ quản lý nhắn riêng cho nhân viên. Để riêng một danh sách, không trộn vào messages,
     * nên mọi chỗ gửi messages cho khách tự nhiên không bao giờ có tin này. Mã tin dùng chung bộ đếm với messages.
     */
    public final List<Map<String, Object>> internalMessages = new ArrayList<>();

    // Chỉ nằm trong RAM
    public long lastMessageId;
    /** Mã tin do client đặt, để bỏ qua tin gửi trùng. */
    public final Set<String> cids = new HashSet<>();
    public WebSocketConnection customerConn;
    /** Lúc khách mất kết nối, để biết khách đã bỏ hàng đợi chưa. */
    public long customerLeftAt;
    /** Lúc có tin nhắn gần nhất, để biết cuộc chat đã im lặng bao lâu. */
    public long lastMessageAt;
    /** Đã nhắc nhân viên / đã báo quản lý cho tin khách số mấy, để mỗi tin chỉ nhắc một lần. */
    public long remindedFor;
    public long escalatedFor;
}
