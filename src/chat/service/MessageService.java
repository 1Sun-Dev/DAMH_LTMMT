package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Identity;
import chat.model.Session;
import chat.model.SessionStatus;
import chat.net.WebSocketConnection;
import chat.security.AccessControl;
import chat.security.CustomerTokens;
import chat.store.Store;
import chat.util.Json;
import chat.util.Log;
import java.util.Map;

/** Gửi tin nhắn giữa khách và nhân viên, có chống trùng bằng cid. */
public final class MessageService {
    public static final int MAX_TEXT = 2000;

    private final ChatState state;
    private final AccessControl access;
    private final Notifier notifier;
    private final Store store;
    private final CustomerTokens tokens;

    public MessageService(ChatState state, AccessControl access, Notifier notifier, Store store, CustomerTokens tokens) {
        this.state = state;
        this.access = access;
        this.notifier = notifier;
        this.store = store;
        this.tokens = tokens;
    }

    public void send(WebSocketConnection c, Map<String, Object> m) {
        synchronized (state) {
            Identity cl = access.client(c);
            if (cl == null) return;
            String text = Json.str(m, "text");
            if (text == null || text.trim().isEmpty()) { notifier.error(c, "Tin nhắn trống"); return; }
            if (text.length() > MAX_TEXT) { notifier.error(c, "Tin nhắn quá dài (tối đa " + MAX_TEXT + " ký tự)"); return; }
            String cid = Json.str(m, "cid");
            if (cid != null && cid.length() > 64) cid = null;

            Session s;
            String from, name;
            if (cl.agent) {
                Agent a = state.agents.get(cl.id);
                s = access.ownedSession(c, a, Json.str(m, "sessionId"));
                if (s == null) return;
                from = "agent";
                name = a.name;
            } else {
                s = state.sessions.get(cl.id);
                if (s.status == SessionStatus.ENDED) { notifier.error(c, "Phiên đã kết thúc"); return; }
                from = "customer";
                name = s.customerName;
            }
            if (cid != null && s.cids.contains(cid)) {
                Log.info("Bỏ qua tin trùng cid trong phiên " + s.id);
                return;
            }
            if (!cl.agent) tokens.renew(s);
            notifier.addMessage(s, from, name, text, cid);
            store.sessions.save(s);
        }
    }
}
