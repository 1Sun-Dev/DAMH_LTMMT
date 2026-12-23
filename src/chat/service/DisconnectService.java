package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Identity;
import chat.model.Session;
import chat.net.WebSocketConnection;
import chat.security.CustomerTokens;
import chat.util.Json;
import chat.util.Log;

/** Xử lý khi một kết nối bị ngắt: đánh dấu offline và báo phía bên kia. */
public final class DisconnectService {
    private final ChatState state;
    private final Notifier notifier;
    private final CustomerTokens tokens;
    private final long agentGraceMs;

    public DisconnectService(ChatState state, Notifier notifier, CustomerTokens tokens, long agentGraceMs) {
        this.state = state;
        this.notifier = notifier;
        this.tokens = tokens;
        this.agentGraceMs = agentGraceMs;
    }

    public void disconnected(WebSocketConnection c) {
        Object att = c.attachment;
        if (!(att instanceof Identity)) return;
        Identity cl = (Identity) att;
        synchronized (state) {
            if (cl.agent) {
                Agent a = state.agents.get(cl.id);
                if (a == null || a.conn != c) return; // đã có kết nối mới thay thế
                a.conn = null;
                a.online = false;
                a.disconnectedAt = System.currentTimeMillis();
                Log.info("Nhân viên " + a.username + " OFFLINE (giữ phiên tối đa " + agentGraceMs / 1000 + "s)");
                for (String sid : a.sessions) {
                    Session s = state.sessions.get(sid);
                    notifier.sendCustomer(s, Json.obj("type", "presence", "online", false));
                }
                notifier.broadcastAgents();
            } else {
                Session s = state.sessions.get(cl.id);
                if (s == null || s.customerConn != c) return;
                s.customerConn = null;
                tokens.renew(s); // hạn tính từ lúc khách rời đi
                Log.info("Khách phiên " + s.id + " OFFLINE");
                notifier.sendAgentOf(s, Json.obj("type", "presence", "sessionId", s.id, "online", false));
            }
        }
    }
}
