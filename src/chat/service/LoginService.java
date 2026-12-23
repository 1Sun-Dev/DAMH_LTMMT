package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Identity;
import chat.net.WebSocketConnection;
import chat.security.AccessControl;
import chat.security.LoginGuard;
import chat.security.PasswordUtil;
import chat.security.TokenUtil;
import chat.util.Json;
import chat.util.Log;
import chat.util.TextUtil;
import java.util.Map;

/** Nhân viên đăng nhập và đăng xuất. */
public final class LoginService {
    private static final int MAX_LOGIN_FAILS = 5;

    private final ChatState state;
    private final AccessControl access;
    private final Notifier notifier;
    private final Assignment assignment;
    private final AgentConnector connector;
    private final LoginGuard guard;

    public LoginService(ChatState state, AccessControl access, Notifier notifier, Assignment assignment, AgentConnector connector, LoginGuard guard) {
        this.state = state;
        this.access = access;
        this.notifier = notifier;
        this.assignment = assignment;
        this.connector = connector;
        this.guard = guard;
    }

    public void login(WebSocketConnection c, Map<String, Object> m) {
        String user = Json.str(m, "username"), pass = Json.str(m, "password");
        Agent a;
        synchronized (state) {
            if (access.identified(c)) { notifier.error(c, "Kết nối đã được định danh"); return; }
            a = user == null ? null : state.agents.get(user);
        }
        // Đang bị chặn thì khỏi băm: đúng mật khẩu cũng phải chờ, và không tốn CPU cho kẻ dò
        boolean allowed = guard.tryAttempt(user, c.ip);
        // Băm PBKDF2 ngoài khoá (mất vài chục ms). passwordHash không đổi nên đọc an toàn.
        // Với username không tồn tại vẫn băm 1 lần để thời gian phản hồi như nhau.
        boolean ok = allowed && pass != null && pass.length() <= 200 && a != null && PasswordUtil.verify(pass, a.passwordHash);
        if (allowed && a == null && pass != null) PasswordUtil.hash(pass);
        if (ok) guard.success(user, c.ip);
        long wait = guard.waitSeconds(user, c.ip);

        synchronized (state) {
            if (!ok) {
                Identity tmp = c.attachment instanceof Identity ? (Identity) c.attachment : new Identity(false, null);
                c.attachment = tmp;
                tmp.loginFails++;
                Log.warn("WS#" + c.id + " đăng nhập THẤT BẠI user=" + TextUtil.safe(user) + " (lần " + tmp.loginFails + ")");
                c.send(Json.stringify(Json.obj("type", "login_error", "message", wait > 0
                        ? "Sai quá nhiều lần. Vui lòng thử lại sau " + (wait + 59) / 60 + " phút."
                        : "Sai tên đăng nhập hoặc mật khẩu")));
                if (tmp.loginFails >= MAX_LOGIN_FAILS) c.close(1008, "Sai mật khẩu quá nhiều lần");
                return;
            }
            if (a.token != null) state.agentByToken.remove(a.token); // token cũ hết hiệu lực
            a.token = TokenUtil.newToken();
            state.agentByToken.put(a.token, a);
            Log.info("Nhân viên " + a.username + " ĐĂNG NHẬP thành công");
            connector.attach(c, a);
        }
    }

    public void logout(WebSocketConnection c) {
        synchronized (state) {
            Agent a = access.requireAgent(c);
            if (a == null) return;
            Log.info("Nhân viên " + a.username + " ĐĂNG XUẤT");
            state.agentByToken.remove(a.token);
            a.token = null;
            a.conn = null;
            a.online = false;
            c.attachment = null;
            assignment.requeueFront(a, "Nhân viên đã đăng xuất, bạn được ưu tiên đưa lên đầu hàng đợi.");
            c.send(Json.stringify(Json.obj("type", "logged_out")));
            notifier.broadcastAgents();
        }
    }
}
