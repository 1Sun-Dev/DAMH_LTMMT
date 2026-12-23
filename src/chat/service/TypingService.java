package chat.service;

import chat.model.ChatState;
import chat.model.Identity;
import chat.model.Session;
import chat.model.SessionStatus;
import chat.net.WebSocketConnection;
import chat.security.AccessControl;
import chat.util.Json;
import java.util.Map;

/** Báo "đang gõ" cho phía bên kia. */
public final class TypingService {
    private final ChatState state;
    private final AccessControl access;
    private final Notifier notifier;

    public TypingService(ChatState state, AccessControl access, Notifier notifier) {
        this.state = state;
        this.access = access;
        this.notifier = notifier;
    }

    public void typing(WebSocketConnection c, Map<String, Object> m) {
        synchronized (state) {
            Identity cl = access.client(c);
            if (cl == null) return;
            boolean on = Boolean.TRUE.equals(m.get("typing"));
            if (cl.agent) {
                Session s = access.ownedSession(c, state.agents.get(cl.id), Json.str(m, "sessionId"));
                if (s != null) notifier.sendCustomer(s, Json.obj("type", "typing", "typing", on));
            } else {
                Session s = state.sessions.get(cl.id);
                if (s.status == SessionStatus.ACTIVE) notifier.sendAgentOf(s, Json.obj("type", "typing", "sessionId", s.id, "typing", on));
            }
        }
    }
}
