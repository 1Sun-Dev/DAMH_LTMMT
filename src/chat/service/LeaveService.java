package chat.service;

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

/** Khách bấm Thoát: kết thúc phiên nếu còn mở và thu hồi token, để người dùng sau không vào lại được. */
public final class LeaveService {
    private final ChatState state;
    private final AccessControl access;
    private final Notifier notifier;
    private final CustomerTokens tokens;
    private final EndSessionService endSession;
    private final Store store;

    public LeaveService(ChatState state, AccessControl access, Notifier notifier, CustomerTokens tokens,
                        EndSessionService endSession, Store store) {
        this.state = state;
        this.access = access;
        this.notifier = notifier;
        this.tokens = tokens;
        this.endSession = endSession;
        this.store = store;
    }

    public void leave(WebSocketConnection c, Map<String, Object> m) {
        synchronized (state) {
            Identity cl = access.client(c);
            if (cl == null) return;
            if (cl.agent) { notifier.error(c, "Nhân viên dùng lệnh logout"); return; }
            Session s = state.sessions.get(cl.id);
            if (s.status != SessionStatus.ENDED) endSession.end(c, m);
            tokens.revoke(s);
            s.customerConn = null;
            c.attachment = null;
            store.sessions.save(s);
            Log.info("Khách phiên " + s.id + " THOÁT, token đã thu hồi");
            c.send(Json.stringify(Json.obj("type", "left")));
        }
    }
}
