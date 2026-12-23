package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Identity;
import chat.model.Session;
import chat.net.WebSocketConnection;
import chat.security.AccessControl;
import chat.security.CustomerTokens;
import chat.store.Store;
import chat.util.Json;
import chat.util.Log;
import java.util.Map;

/** Kết nối lại bằng token sau khi rớt mạng hoặc tải lại trang. */
public final class ResumeService {
    private final ChatState state;
    private final AccessControl access;
    private final Notifier notifier;
    private final Views views;
    private final AgentConnector connector;
    private final CustomerTokens tokens;
    private final Store store;

    public ResumeService(ChatState state, AccessControl access, Notifier notifier, Views views, AgentConnector connector,
                         CustomerTokens tokens, Store store) {
        this.state = state;
        this.access = access;
        this.notifier = notifier;
        this.views = views;
        this.connector = connector;
        this.tokens = tokens;
        this.store = store;
    }

    public void resume(WebSocketConnection c, Map<String, Object> m) {
        synchronized (state) {
            if (access.identified(c)) { notifier.error(c, "Kết nối đã được định danh"); return; }
            String token = Json.str(m, "token");
            if (token == null) { c.send(Json.stringify(Json.obj("type", "resume_failed"))); return; }
            Agent a = state.agentByToken.get(token);
            if (a != null) {
                Log.info("Nhân viên " + a.username + " KẾT NỐI LẠI bằng token");
                connector.attach(c, a);
                return;
            }
            Session s = tokens.find(token);
            if (s == null) {
                Log.info("WS#" + c.id + " token không hợp lệ/hết hạn");
                c.send(Json.stringify(Json.obj("type", "resume_failed")));
                return;
            }
            if (s.customerConn != null && s.customerConn != c) {
                WebSocketConnection old = s.customerConn;
                old.attachment = null;
                old.close(4000, "Mở ở nơi khác");
            }
            s.customerConn = c;
            tokens.renew(s);
            store.sessions.save(s);
            c.attachment = new Identity(false, s.id);
            Log.info("Khách phiên " + s.id + " KẾT NỐI LẠI, gửi lại " + s.messages.size() + " tin");
            // Gửi lại toàn bộ trạng thái + lịch sử; client vẽ lại từ đầu nên không mất/không trùng
            c.send(Json.stringify(Json.obj("type", "state", "session", views.customerView(s))));
            notifier.sendAgentOf(s, Json.obj("type", "presence", "sessionId", s.id, "online", true));
        }
    }
}
