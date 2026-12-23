package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Session;
import chat.util.Json;
import java.util.Map;

/** Dựng dữ liệu JSON gửi cho client (chỉ các trường mỗi bên được xem). */
public final class Views {
    private final ChatState state;

    public Views(ChatState state) {
        this.state = state;
    }

    public Map<String, Object> statusMsg(Session s) {
        int pos = 0, k = 0;
        for (String sid : state.queue) { k++; if (sid.equals(s.id)) pos = k; }
        return statusMsg(s, pos);
    }

    public Map<String, Object> statusMsg(Session s, int pos) {
        Agent a = s.agent == null ? null : state.agents.get(s.agent);
        return Json.obj("type", "status", "status", s.status.name().toLowerCase(), "position", pos,
                "agentName", a == null ? null : a.name, "agentOnline", a != null && a.online, "rating", s.rating);
    }

    public Map<String, Object> customerView(Session s) {
        Map<String, Object> v = statusMsg(s);
        v.remove("type");
        v.put("id", s.id);
        v.put("name", s.customerName);
        v.put("issue", s.issue);
        v.put("messages", s.messages);
        return v;
    }

    public Map<String, Object> agentView(Session s) {
        return Json.obj("id", s.id, "customerName", s.customerName, "issue", s.issue, "createdAt", s.createdAt,
                "customerOnline", s.customerConn != null, "messages", s.messages);
    }
}
