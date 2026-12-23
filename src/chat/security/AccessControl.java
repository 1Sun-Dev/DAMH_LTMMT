package chat.security;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Identity;
import chat.model.Session;
import chat.model.SessionStatus;
import chat.net.WebSocketConnection;
import chat.util.Json;
import chat.util.Log;
import chat.util.TextUtil;

/** Kiểm tra quyền: kết nối này là ai, và có được đụng vào phiên này không. */
public final class AccessControl {
    private final ChatState state;

    public AccessControl(ChatState state) {
        this.state = state;
    }

    /** Kết nối đã gắn với một khách/nhân viên chưa (Identity có id == null chỉ dùng đếm lần đăng nhập sai). */
    public boolean identified(WebSocketConnection c) {
        return c.attachment instanceof Identity && ((Identity) c.attachment).id != null;
    }

    public Identity client(WebSocketConnection c) {
        Object att = c.attachment;
        if (att instanceof Identity && ((Identity) att).id != null) return (Identity) att;
        error(c, "Bạn chưa đăng nhập / chưa tham gia");
        return null;
    }

    public Agent requireAgent(WebSocketConnection c) {
        Identity cl = client(c);
        if (cl == null) return null;
        if (!cl.agent) {
            Log.warn("WS#" + c.id + " khách cố gọi lệnh của nhân viên -> từ chối");
            error(c, "Không có quyền thực hiện lệnh này");
            return null;
        }
        return state.agents.get(cl.id);
    }

    /** Nhân viên chỉ được thao tác trên phiên ĐANG ACTIVE và DO MÌNH phụ trách. */
    public Session ownedSession(WebSocketConnection c, Agent a, String sid) {
        Session s = sid == null ? null : state.sessions.get(sid);
        if (a == null || s == null || s.status != SessionStatus.ACTIVE || !a.username.equals(s.agent)) {
            Log.warn("WS#" + c.id + " " + (a == null ? "?" : a.username) + " truy cập phiên " + TextUtil.safe(sid) + " không thuộc quyền -> từ chối");
            error(c, "Không có quyền với phiên này");
            return null;
        }
        return s;
    }

    public String who(WebSocketConnection c) {
        Object att = c.attachment;
        if (!(att instanceof Identity) || ((Identity) att).id == null) return "(chưa định danh)";
        Identity cl = (Identity) att;
        return cl.agent ? "nv:" + cl.id : "khách:" + cl.id;
    }

    private static void error(WebSocketConnection c, String msg) {
        c.send(Json.stringify(Json.obj("type", "error", "message", msg)));
    }
}
