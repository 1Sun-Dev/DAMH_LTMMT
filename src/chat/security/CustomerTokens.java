package chat.security;

import chat.model.ChatState;
import chat.model.Session;

/** Vòng đời token của khách: cấp, gia hạn, tra cứu (kiểm tra hạn), thu hồi. Gọi khi đang giữ khoá state. */
public final class CustomerTokens {
    private final ChatState state;
    private final long ttlMs;

    public CustomerTokens(ChatState state, SecurityConfig config) {
        this.state = state;
        this.ttlMs = config.customerTokenTtlMs;
    }

    public void issue(Session s) {
        s.customerToken = TokenUtil.newToken();
        state.sessionByToken.put(s.customerToken, s);
        renew(s);
    }

    /** Khách còn hoạt động -> tính lại hạn từ bây giờ. */
    public void renew(Session s) {
        if (s.customerToken != null) s.tokenExpiresAt = System.currentTimeMillis() + ttlMs;
    }

    /** Trả về phiên của token; null nếu token sai, đã thu hồi hoặc hết hạn. */
    public Session find(String token) {
        Session s = state.sessionByToken.get(token);
        if (s == null) return null;
        // Khách đang kết nối thì vẫn đang hoạt động, không tính là hết hạn
        if (s.customerConn == null && System.currentTimeMillis() >= s.tokenExpiresAt) {
            revoke(s);
            return null;
        }
        return s;
    }

    /** Token mất hiệu lực ngay, kể cả khi ai đó đã chép được nó. */
    public void revoke(Session s) {
        if (s.customerToken != null) state.sessionByToken.remove(s.customerToken);
        s.customerToken = null;
        s.tokenExpiresAt = 0;
    }
}
