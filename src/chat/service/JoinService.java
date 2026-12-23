package chat.service;

import chat.model.ChatState;
import chat.model.Identity;
import chat.model.Session;
import chat.net.WebSocketConnection;
import chat.security.AccessControl;
import chat.security.CustomerTokens;
import chat.store.Store;
import chat.util.Json;
import chat.util.Log;
import chat.util.TextUtil;
import java.util.Map;
import java.util.UUID;

/** Khách bắt đầu: tạo phiên chat mới và vào cuối hàng đợi. */
public final class JoinService {
    private final ChatState state;
    private final AccessControl access;
    private final Notifier notifier;
    private final Views views;
    private final Assignment assignment;
    private final Store store;
    private final CustomerTokens tokens;

    public JoinService(ChatState state, AccessControl access, Notifier notifier, Views views, Assignment assignment, Store store, CustomerTokens tokens) {
        this.state = state;
        this.access = access;
        this.notifier = notifier;
        this.views = views;
        this.assignment = assignment;
        this.store = store;
        this.tokens = tokens;
    }

    public void join(WebSocketConnection c, Map<String, Object> m) {
        synchronized (state) {
            if (access.identified(c)) { notifier.error(c, "Kết nối đã được định danh"); return; }
            String name = TextUtil.clean(Json.str(m, "name"), 50);
            String issue = TextUtil.clean(Json.str(m, "issue"), 300);
            if (name == null || issue == null) { notifier.error(c, "Vui lòng nhập tên (≤50 ký tự) và vấn đề (≤300 ký tự)"); return; }

            Session s = new Session();
            s.id = UUID.randomUUID().toString().substring(0, 8);
            s.customerName = name;
            s.issue = issue;
            s.createdAt = System.currentTimeMillis();
            s.customerConn = c;
            state.sessions.put(s.id, s);
            tokens.issue(s);
            c.attachment = new Identity(false, s.id);
            state.queue.addLast(s.id);
            Log.info("Khách \"" + name + "\" tạo phiên " + s.id + ", vào cuối hàng đợi (dài " + state.queue.size() + ")");

            c.send(Json.stringify(Json.obj("type", "joined", "token", s.customerToken, "session", views.customerView(s))));
            notifier.addMessage(s, "system", "Hệ thống", "Bạn đã vào hàng đợi. Vấn đề: " + issue, null);
            store.sessions.save(s);
            assignment.assignWaiting();
        }
    }
}
