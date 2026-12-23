package chat.model;

import chat.net.WebSocketConnection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Một phiên chat của khách, kèm toàn bộ lịch sử tin nhắn. */
public final class Session {
    public String id, customerToken, customerName, issue, agent;
    public SessionStatus status = SessionStatus.WAITING;
    public long createdAt, endedAt, seq, tokenExpiresAt;
    public int rating;
    public String ratingComment = "";
    public final List<Map<String, Object>> messages = new ArrayList<>();
    public final Set<String> cids = new HashSet<>(); // mã tin phía client -> chống trùng khi gửi lại
    public WebSocketConnection customerConn;
}
