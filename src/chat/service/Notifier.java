package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Session;
import chat.model.SessionStatus;
import chat.net.WebSocketConnection;
import chat.util.Json;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Gửi sự kiện xuống đúng người: một khách, nhân viên phụ trách, hoặc mọi nhân viên. Gọi khi đang giữ khoá state. */
public final class Notifier {
    private final ChatState state;
    private final Views views;

    public Notifier(ChatState state, Views views) {
        this.state = state;
        this.views = views;
    }

    /** Thêm tin vào lịch sử và gửi cho cả khách lẫn nhân viên phụ trách. Phải giữ khoá. */
    public void addMessage(Session s, String from, String name, String text, String cid) {
        Map<String, Object> msg = Json.obj("id", ++s.seq, "from", from, "name", name, "text", text,
                "ts", System.currentTimeMillis(), "cid", cid);
        s.messages.add(msg);
        if (cid != null) s.cids.add(cid);
        Map<String, Object> ev = Json.obj("type", "message", "sessionId", s.id, "message", msg);
        sendCustomer(s, ev);
        sendAgentOf(s, ev);
    }

    public void broadcastQueue() {
        int pos = 0;
        List<Object> items = new ArrayList<>();
        for (String sid : state.queue) {
            Session s = state.sessions.get(sid);
            pos++;
            items.add(Json.obj("sessionId", s.id, "name", s.customerName, "issue", s.issue, "since", s.createdAt));
            sendCustomer(s, views.statusMsg(s, pos));
        }
        Map<String, Object> ev = Json.obj("type", "queue", "items", items);
        for (Agent a : state.agents.values()) send(a.conn, ev);
    }

    public void sendQueueTo(Agent a) {
        List<Object> items = new ArrayList<>();
        for (String sid : state.queue) {
            Session s = state.sessions.get(sid);
            items.add(Json.obj("sessionId", s.id, "name", s.customerName, "issue", s.issue, "since", s.createdAt));
        }
        send(a.conn, Json.obj("type", "queue", "items", items));
    }

    public void broadcastAgents() {
        List<Object> list = new ArrayList<>();
        for (Agent a : state.agents.values())
            list.add(Json.obj("username", a.username, "name", a.name, "online", a.online, "load", a.sessions.size()));
        Map<String, Object> ev = Json.obj("type", "agents", "agents", list);
        for (Agent a : state.agents.values()) send(a.conn, ev);
    }

    public void sendCustomer(Session s, Map<String, Object> ev) {
        if (s != null) send(s.customerConn, ev);
    }

    public void sendAgentOf(Session s, Map<String, Object> ev) {
        if (s.agent != null && s.status == SessionStatus.ACTIVE) send(state.agents.get(s.agent).conn, ev);
    }

    public void send(WebSocketConnection c, Map<String, Object> ev) {
        if (c != null) c.send(Json.stringify(ev));
    }

    public void error(WebSocketConnection c, String msg) {
        c.send(Json.stringify(Json.obj("type", "error", "message", msg)));
    }
}
