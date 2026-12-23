package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Identity;
import chat.model.Session;
import chat.model.SessionStatus;
import chat.net.WebSocketConnection;
import chat.security.AccessControl;
import chat.store.Store;
import chat.util.Json;
import chat.util.Log;
import java.util.Map;

/** Kết thúc phiên chat (từ phía khách hoặc nhân viên). */
public final class EndSessionService {
    private final ChatState state;
    private final AccessControl access;
    private final Notifier notifier;
    private final Views views;
    private final Assignment assignment;
    private final Store store;

    public EndSessionService(ChatState state, AccessControl access, Notifier notifier, Views views, Assignment assignment, Store store) {
        this.state = state;
        this.access = access;
        this.notifier = notifier;
        this.views = views;
        this.assignment = assignment;
        this.store = store;
    }

    public void end(WebSocketConnection c, Map<String, Object> m) {
        synchronized (state) {
            Identity cl = access.client(c);
            if (cl == null) return;
            Session s;
            String by;
            if (cl.agent) {
                Agent a = state.agents.get(cl.id);
                s = access.ownedSession(c, a, Json.str(m, "sessionId"));
                if (s == null) return;
                by = a.name;
            } else {
                s = state.sessions.get(cl.id);
                if (s.status == SessionStatus.ENDED) return;
                by = s.customerName;
            }
            Agent a = s.agent == null ? null : state.agents.get(s.agent);
            state.queue.remove(s.id);
            if (a != null) a.sessions.remove(s.id);
            s.status = SessionStatus.ENDED;
            s.endedAt = System.currentTimeMillis();
            Log.info("KẾT THÚC phiên " + s.id + " bởi " + (cl.agent ? "nhân viên " + cl.id : "khách"));
            notifier.addMessage(s, "system", "Hệ thống", "Phiên chat đã kết thúc bởi " + by + ".", null);
            if (a != null) notifier.send(a.conn, Json.obj("type", "session_ended", "sessionId", s.id, "by", by));
            notifier.sendCustomer(s, views.statusMsg(s));
            store.sessions.save(s);
            assignment.assignWaiting(); // có chỗ trống -> phân khách tiếp theo
            notifier.broadcastAgents();
        }
    }
}
