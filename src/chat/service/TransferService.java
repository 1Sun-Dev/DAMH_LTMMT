package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Session;
import chat.net.WebSocketConnection;
import chat.security.AccessControl;
import chat.store.Store;
import chat.util.Json;
import chat.util.Log;
import java.util.Map;

/** Chuyển khách từ nhân viên này sang nhân viên khác. */
public final class TransferService {
    private final ChatState state;
    private final AccessControl access;
    private final Notifier notifier;
    private final Views views;
    private final Assignment assignment;
    private final Store store;

    public TransferService(ChatState state, AccessControl access, Notifier notifier, Views views, Assignment assignment, Store store) {
        this.state = state;
        this.access = access;
        this.notifier = notifier;
        this.views = views;
        this.assignment = assignment;
        this.store = store;
    }

    public void transfer(WebSocketConnection c, Map<String, Object> m) {
        synchronized (state) {
            Agent from = access.requireAgent(c);
            if (from == null) return;
            Session s = access.ownedSession(c, from, Json.str(m, "sessionId"));
            if (s == null) return;
            Agent to = state.agents.get(String.valueOf(Json.str(m, "to")));
            if (to == null || to == from) { notifier.error(c, "Nhân viên nhận không hợp lệ"); return; }
            if (!to.online) { notifier.error(c, to.name + " đang offline"); return; }
            if (to.sessions.size() >= Assignment.MAX_PER_AGENT) { notifier.error(c, to.name + " đã đủ " + Assignment.MAX_PER_AGENT + " khách"); return; }

            from.sessions.remove(s.id);
            to.sessions.add(s.id);
            s.agent = to.username;
            Log.info("CHUYỂN phiên " + s.id + ": " + from.username + " → " + to.username);
            notifier.send(from.conn, Json.obj("type", "session_removed", "sessionId", s.id, "reason", "Đã chuyển cho " + to.name));
            notifier.send(to.conn, Json.obj("type", "session_start", "session", views.agentView(s), "note", "Được chuyển từ " + from.name));
            notifier.addMessage(s, "system", "Hệ thống", "Bạn được chuyển từ " + from.name + " sang " + to.name, null);
            notifier.sendCustomer(s, views.statusMsg(s));
            store.sessions.save(s);
            assignment.assignWaiting(); // người chuyển vừa có thêm chỗ trống
            notifier.broadcastAgents();
        }
    }
}
