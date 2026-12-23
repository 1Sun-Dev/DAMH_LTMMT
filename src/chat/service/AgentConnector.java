package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Identity;
import chat.net.WebSocketConnection;
import chat.util.Json;
import java.util.ArrayList;
import java.util.List;

/** Gắn một kết nối vào nhân viên; dùng chung cho đăng nhập và kết nối lại. */
public final class AgentConnector {
    private final ChatState state;
    private final Notifier notifier;
    private final Views views;
    private final Assignment assignment;

    public AgentConnector(ChatState state, Notifier notifier, Views views, Assignment assignment) {
        this.state = state;
        this.notifier = notifier;
        this.views = views;
        this.assignment = assignment;
    }

    /** Gắn kết nối cho nhân viên (đăng nhập hoặc kết nối lại). Gọi khi đang giữ khoá. */
    public void attach(WebSocketConnection c, Agent a) {
        if (a.conn != null && a.conn != c) {
            WebSocketConnection old = a.conn;
            old.attachment = null; // để onClose của kết nối cũ không đánh dấu offline
            old.send(Json.stringify(Json.obj("type", "error", "message", "Tài khoản đã đăng nhập ở nơi khác")));
            old.close(4000, "Đăng nhập nơi khác");
        }
        a.conn = c;
        a.online = true;
        a.disconnectedAt = 0;
        c.attachment = new Identity(true, a.username);

        List<Object> list = new ArrayList<>();
        for (String sid : a.sessions) list.add(views.agentView(state.sessions.get(sid)));
        c.send(Json.stringify(Json.obj("type", "login_ok", "token", a.token, "username", a.username,
                "name", a.name, "maxSessions", Assignment.MAX_PER_AGENT, "sessions", list)));
        for (String sid : a.sessions) notifier.sendCustomer(state.sessions.get(sid), Json.obj("type", "presence", "online", true));
        assignment.assignWaiting();     // có thể nhận khách đang chờ
        notifier.broadcastAgents();
        notifier.sendQueueTo(a);
    }
}
