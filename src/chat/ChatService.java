package chat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Nghiệp vụ chat hỗ trợ khách hàng.
 *
 * ĐỒNG BỘ LUỒNG: mỗi kết nối có luồng đọc riêng nên nhiều luồng có thể gọi vào đây cùng lúc.
 * Toàn bộ trạng thái dùng chung (phiên, hàng đợi, nhân viên) chỉ được đọc/ghi bên trong
 * synchronized(this). Bên trong khoá chỉ làm việc nhanh: việc gửi tin chỉ là đẩy vào hàng đợi
 * của kết nối (không chặn), việc ghi file giao cho luồng của Store. Thao tác chậm duy nhất
 * (băm PBKDF2 khi đăng nhập) được làm NGOÀI khoá.
 */
public final class ChatService implements WebSocketConnection.Handler {
    public static final int MAX_PER_AGENT = 3;
    public static final int MAX_TEXT = 2000;
    private static final int MAX_LOGIN_FAILS = 5;

    enum Status { WAITING, ACTIVE, ENDED }

    /** Danh tính gắn với một kết nối sau khi đăng nhập / tham gia. */
    static final class Client {
        final boolean agent;
        /** Kết nối của trang giám sát: KHÔNG phải nhân viên online, không nhận khách, không gửi lệnh chat. */
        final boolean monitor;
        final String id; // username nhân viên/giám sát hoặc mã phiên của khách
        int loginFails;
        Client(boolean agent, String id) { this(agent, false, id); }
        Client(boolean agent, boolean monitor, String id) { this.agent = agent; this.monitor = monitor; this.id = id; }
    }

    static final class Agent {
        final String username, name, passwordHash;
        String token;
        WebSocketConnection conn;
        boolean online;
        long disconnectedAt;
        final Set<String> sessions = new LinkedHashSet<>();
        Agent(String u, String n, String h) { username = u; name = n; passwordHash = h; }
    }

    static final class Session {
        String id, customerToken, customerName, issue, agent;
        Status status = Status.WAITING;
        long createdAt, endedAt, seq;
        /** "Đã xem đến tin id": mỗi phía một giá trị, chỉ được tăng. File phiên cũ không có -> 0. */
        long seenByCustomer, seenByAgent;
        int rating;
        String ratingComment = "";
        final List<Map<String, Object>> messages = new ArrayList<>();
        final Set<String> cids = new HashSet<>(); // mã tin phía client -> chống trùng khi gửi lại
        WebSocketConnection customerConn;
    }

    private final Store store;
    private final long agentGraceMs;
    private final Map<String, Agent> agents = new LinkedHashMap<>();       // username -> Agent
    private final Map<String, Agent> agentByToken = new HashMap<>();
    private final Map<String, Session> sessions = new HashMap<>();
    private final Map<String, Session> sessionByToken = new HashMap<>();
    private final Deque<String> queue = new ArrayDeque<>();                // mã phiên đang chờ
    private final Map<String, String> monitorTokens = new HashMap<>();     // token giám sát -> username
    private volatile Monitor monitor;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "kiem-tra-nv");
        t.setDaemon(true);
        return t;
    });

    public ChatService(Store store, long agentGraceMs) throws java.io.IOException {
        this.store = store;
        this.agentGraceMs = agentGraceMs;
        for (Map<String, Object> a : store.loadOrCreateAgents()) {
            Agent ag = new Agent(Json.str(a, "username"), Json.str(a, "name"), Json.str(a, "password"));
            agents.put(ag.username, ag);
        }
        loadSessions();
        // Mỗi giây kiểm tra nhân viên mất kết nối quá hạn
        timer.scheduleAtFixedRate(this::checkAgentTimeouts, 1, 1, TimeUnit.SECONDS);
    }

    public void stop() { timer.shutdownNow(); }

    public void setMonitor(Monitor m) { this.monitor = m; }

    // ===================== SỰ KIỆN KẾT NỐI =====================

    @Override
    public void onOpen(WebSocketConnection c) {
        Log.info("WS#" + c.id + " MỞ kết nối từ " + c.remote);
    }

    @Override
    public void onText(WebSocketConnection c, String text) {
        Map<String, Object> m;
        try {
            m = Json.parseObject(text);
        } catch (Json.JsonException e) {
            Log.warn("WS#" + c.id + " JSON hỏng: " + e.getMessage());
            error(c, "JSON không hợp lệ");
            return;
        }
        String type = Json.str(m, "type");
        if (type == null) { error(c, "Thiếu trường type"); return; }
        if (type.equals("ping")) { c.send(Json.stringify(Json.obj("type", "pong"))); return; }
        Log.info("WS#" + c.id + " ← " + who(c) + " type=" + type);
        try {
            switch (type) {
                case "agent_login": agentLogin(c, m); break; // tự quản lý khoá (băm ngoài khoá)
                case "customer_join": customerJoin(c, m); break;
                case "resume": resume(c, m); break;
                case "msg": message(c, m); break;
                case "typing": typing(c, m); break;
                case "seen": seen(c, m); break;
                case "end_session": endSession(c, m); break;
                case "rate": rate(c, m); break;
                case "transfer": transfer(c, m); break;
                case "logout": logout(c); break;
                case "monitor_subscribe": monitorSubscribe(c, m); break; // tự quản lý khoá
                default: error(c, "Loại tin không hỗ trợ: " + type);
            }
        } catch (RuntimeException e) {
            Log.error("WS#" + c.id + " lỗi xử lý " + type + ": " + e);
            error(c, "Lỗi xử lý yêu cầu");
        }
    }

    @Override
    public void onClose(WebSocketConnection c) {
        Object att = c.attachment;
        if (!(att instanceof Client)) return;
        Client cl = (Client) att;
        if (cl.monitor) { // trang giám sát không ảnh hưởng trạng thái chat
            Monitor mon = monitor;
            if (mon != null) mon.unsubscribe(c);
            Log.info("Trang giám sát của " + cl.id + " đóng");
            return;
        }
        synchronized (this) {
            if (cl.agent) {
                Agent a = agents.get(cl.id);
                if (a == null || a.conn != c) return; // đã có kết nối mới thay thế
                a.conn = null;
                a.online = false;
                a.disconnectedAt = System.currentTimeMillis();
                Log.info("Nhân viên " + a.username + " OFFLINE (giữ phiên tối đa " + agentGraceMs / 1000 + "s)");
                for (String sid : a.sessions) {
                    Session s = sessions.get(sid);
                    sendCustomer(s, Json.obj("type", "presence", "online", false));
                }
                broadcastAgents();
            } else {
                Session s = sessions.get(cl.id);
                if (s == null || s.customerConn != c) return;
                s.customerConn = null;
                Log.info("Khách phiên " + s.id + " OFFLINE");
                sendAgentOf(s, Json.obj("type", "presence", "sessionId", s.id, "online", false));
            }
        }
    }

    // ===================== KHÁCH HÀNG =====================

    private synchronized void customerJoin(WebSocketConnection c, Map<String, Object> m) {
        if (identified(c)) { error(c, "Kết nối đã được định danh"); return; }
        String name = clean(Json.str(m, "name"), 50);
        String issue = clean(Json.str(m, "issue"), 300);
        if (name == null || issue == null) { error(c, "Vui lòng nhập tên (≤50 ký tự) và vấn đề (≤300 ký tự)"); return; }

        Session s = new Session();
        s.id = UUID.randomUUID().toString().substring(0, 8);
        s.customerToken = PasswordUtil.newToken();
        s.customerName = name;
        s.issue = issue;
        s.createdAt = System.currentTimeMillis();
        s.customerConn = c;
        sessions.put(s.id, s);
        sessionByToken.put(s.customerToken, s);
        c.attachment = new Client(false, s.id);
        c.label = "khách (phiên " + s.id + ")";
        queue.addLast(s.id);
        Log.info("Khách \"" + name + "\" tạo phiên " + s.id + ", vào cuối hàng đợi (dài " + queue.size() + ")");

        c.send(Json.stringify(Json.obj("type", "joined", "token", s.customerToken, "session", customerView(s))));
        addMessage(s, "system", "Hệ thống", "Bạn đã vào hàng đợi. Vấn đề: " + issue, null);
        persist(s);
        assignWaiting();
    }

    // ===================== NHÂN VIÊN =====================

    private void agentLogin(WebSocketConnection c, Map<String, Object> m) {
        String user = Json.str(m, "username"), pass = Json.str(m, "password");
        Agent a;
        synchronized (this) {
            if (identified(c)) { error(c, "Kết nối đã được định danh"); return; }
            a = user == null ? null : agents.get(user);
        }
        // Băm PBKDF2 ngoài khoá (mất vài chục ms). passwordHash không đổi nên đọc an toàn.
        // Với username không tồn tại vẫn băm 1 lần để thời gian phản hồi như nhau.
        boolean ok = pass != null && pass.length() <= 200 && a != null && PasswordUtil.verify(pass, a.passwordHash);
        if (a == null && pass != null) PasswordUtil.hash(pass);

        synchronized (this) {
            if (!ok) {
                loginFailed(c, user, "login_error");
                return;
            }
            if (a.token != null) agentByToken.remove(a.token); // token cũ hết hiệu lực
            a.token = PasswordUtil.newToken();
            agentByToken.put(a.token, a);
            Log.info("Nhân viên " + a.username + " ĐĂNG NHẬP thành công");
            attachAgent(c, a);
        }
    }

    /** Đếm lần đăng nhập sai trên kết nối; sai MAX_LOGIN_FAILS lần thì ngắt. Phải giữ khoá. */
    private void loginFailed(WebSocketConnection c, String user, String replyType) {
        Client tmp = c.attachment instanceof Client ? (Client) c.attachment : new Client(false, null);
        c.attachment = tmp;
        tmp.loginFails++;
        Log.warn("WS#" + c.id + " đăng nhập THẤT BẠI user=" + safe(user) + " (lần " + tmp.loginFails + ")");
        c.send(Json.stringify(Json.obj("type", replyType, "message", "Sai tên đăng nhập hoặc mật khẩu")));
        if (tmp.loginFails >= MAX_LOGIN_FAILS) c.close(1008, "Sai mật khẩu quá nhiều lần");
    }

    // ===================== GIÁM SÁT MẠNG =====================

    /**
     * Đăng ký xem trang giám sát. Chỉ nhân viên hợp lệ: bằng token (của trang nhân viên hoặc token giám sát
     * cấp trước đó) hoặc bằng username/mật khẩu. Kết nối được gắn vai trò MONITOR, không đụng tới Agent
     * -> không tính là nhân viên online, không được phân khách.
     */
    private void monitorSubscribe(WebSocketConnection c, Map<String, Object> m) {
        String token = Json.str(m, "token"), user = Json.str(m, "username"), pass = Json.str(m, "password");
        Agent a;
        synchronized (this) {
            if (identified(c)) { error(c, "Kết nối đã được định danh"); return; }
            if (token != null) {
                Agent byAgentToken = agentByToken.get(token);
                String u = byAgentToken != null ? byAgentToken.username : monitorTokens.get(token);
                a = u == null ? null : agents.get(u);
                if (a == null) {
                    c.send(Json.stringify(Json.obj("type", "monitor_error", "message", "Phiên đăng nhập đã hết hạn, hãy đăng nhập lại")));
                    return;
                }
            } else {
                a = user == null ? null : agents.get(user);
            }
        }
        // Băm mật khẩu NGOÀI khoá (giống agent_login)
        boolean ok = token != null
                || (pass != null && pass.length() <= 200 && a != null && PasswordUtil.verify(pass, a.passwordHash));
        if (token == null && a == null && pass != null) PasswordUtil.hash(pass);

        synchronized (this) {
            if (!ok) {
                loginFailed(c, user, "monitor_error");
                return;
            }
            String mt = token != null && monitorTokens.containsKey(token) ? token : PasswordUtil.newToken();
            monitorTokens.put(mt, a.username);
            c.attachment = new Client(false, true, a.username);
            c.label = "giám sát (" + a.username + ")";
            Log.info("Nhân viên " + a.username + " MỞ TRANG GIÁM SÁT (WS#" + c.id + ")");
            c.send(Json.stringify(Json.obj("type", "monitor_ok", "token", mt, "name", a.name)));
        }
        Monitor mon = monitor;
        if (mon != null) mon.subscribe(c); // Monitor có tập hợp an toàn luồng riêng, không cần khoá chat
    }

    /** Gắn kết nối cho nhân viên (đăng nhập hoặc kết nối lại). Gọi khi đang giữ khoá. */
    private void attachAgent(WebSocketConnection c, Agent a) {
        if (a.conn != null && a.conn != c) {
            WebSocketConnection old = a.conn;
            old.attachment = null; // để onClose của kết nối cũ không đánh dấu offline
            old.label = "đã bị thay thế";
            old.send(Json.stringify(Json.obj("type", "error", "message", "Tài khoản đã đăng nhập ở nơi khác")));
            old.close(4000, "Đăng nhập nơi khác");
        }
        a.conn = c;
        a.online = true;
        a.disconnectedAt = 0;
        c.attachment = new Client(true, a.username);
        c.label = "nhân viên " + a.username;

        List<Object> list = new ArrayList<>();
        for (String sid : a.sessions) list.add(agentView(sessions.get(sid)));
        c.send(Json.stringify(Json.obj("type", "login_ok", "token", a.token, "username", a.username,
                "name", a.name, "maxSessions", MAX_PER_AGENT, "sessions", list)));
        for (String sid : a.sessions) sendCustomer(sessions.get(sid), Json.obj("type", "presence", "online", true));
        assignWaiting();     // có thể nhận khách đang chờ
        broadcastAgents();
        sendQueueTo(a);
    }

    private synchronized void transfer(WebSocketConnection c, Map<String, Object> m) {
        Agent from = requireAgent(c);
        if (from == null) return;
        Session s = ownedSession(c, from, Json.str(m, "sessionId"));
        if (s == null) return;
        Agent to = agents.get(String.valueOf(Json.str(m, "to")));
        if (to == null || to == from) { error(c, "Nhân viên nhận không hợp lệ"); return; }
        if (!to.online) { error(c, to.name + " đang offline"); return; }
        if (to.sessions.size() >= MAX_PER_AGENT) { error(c, to.name + " đã đủ " + MAX_PER_AGENT + " khách"); return; }

        from.sessions.remove(s.id);
        to.sessions.add(s.id);
        s.agent = to.username;
        Log.info("CHUYỂN phiên " + s.id + ": " + from.username + " → " + to.username);
        send(from.conn, Json.obj("type", "session_removed", "sessionId", s.id, "reason", "Đã chuyển cho " + to.name));
        send(to.conn, Json.obj("type", "session_start", "session", agentView(s), "note", "Được chuyển từ " + from.name));
        addMessage(s, "system", "Hệ thống", "Bạn được chuyển từ " + from.name + " sang " + to.name, null);
        sendCustomer(s, statusMsg(s));
        persist(s);
        assignWaiting(); // người chuyển vừa có thêm chỗ trống
        broadcastAgents();
    }

    private synchronized void logout(WebSocketConnection c) {
        Agent a = requireAgent(c);
        if (a == null) return;
        Log.info("Nhân viên " + a.username + " ĐĂNG XUẤT");
        agentByToken.remove(a.token);
        monitorTokens.values().removeIf(u -> u.equals(a.username)); // đăng xuất thì token giám sát cũng hết hạn
        a.token = null;
        a.conn = null;
        a.online = false;
        c.attachment = null;
        c.label = "chưa định danh";
        requeueFront(a, "Nhân viên đã đăng xuất, bạn được ưu tiên đưa lên đầu hàng đợi.");
        c.send(Json.stringify(Json.obj("type", "logged_out")));
        broadcastAgents();
    }

    // ===================== KẾT NỐI LẠI =====================

    private synchronized void resume(WebSocketConnection c, Map<String, Object> m) {
        if (identified(c)) { error(c, "Kết nối đã được định danh"); return; }
        String token = Json.str(m, "token");
        if (token == null) { c.send(Json.stringify(Json.obj("type", "resume_failed"))); return; }
        Agent a = agentByToken.get(token);
        if (a != null) {
            Log.info("Nhân viên " + a.username + " KẾT NỐI LẠI bằng token");
            attachAgent(c, a);
            return;
        }
        Session s = sessionByToken.get(token);
        if (s == null) {
            Log.info("WS#" + c.id + " token không hợp lệ/hết hạn");
            c.send(Json.stringify(Json.obj("type", "resume_failed")));
            return;
        }
        if (s.customerConn != null && s.customerConn != c) {
            WebSocketConnection old = s.customerConn;
            old.attachment = null;
            old.close(4000, "Mở ở nơi khác");
        }
        s.customerConn = c;
        c.attachment = new Client(false, s.id);
        c.label = "khách (phiên " + s.id + ")";
        Log.info("Khách phiên " + s.id + " KẾT NỐI LẠI, gửi lại " + s.messages.size() + " tin");
        // Gửi lại toàn bộ trạng thái + lịch sử; client vẽ lại từ đầu nên không mất/không trùng
        c.send(Json.stringify(Json.obj("type", "state", "session", customerView(s))));
        sendAgentOf(s, Json.obj("type", "presence", "sessionId", s.id, "online", true));
    }

    // ===================== TIN NHẮN =====================

    private synchronized void message(WebSocketConnection c, Map<String, Object> m) {
        Client cl = client(c);
        if (cl == null) return;
        String text = Json.str(m, "text");
        if (text == null || text.trim().isEmpty()) { error(c, "Tin nhắn trống"); return; }
        if (text.length() > MAX_TEXT) { error(c, "Tin nhắn quá dài (tối đa " + MAX_TEXT + " ký tự)"); return; }
        String cid = Json.str(m, "cid");
        if (cid != null && cid.length() > 64) cid = null;

        Session s;
        String from, name;
        if (cl.agent) {
            Agent a = agents.get(cl.id);
            s = ownedSession(c, a, Json.str(m, "sessionId"));
            if (s == null) return;
            from = "agent";
            name = a.name;
        } else {
            s = sessions.get(cl.id);
            if (s.status == Status.ENDED) { error(c, "Phiên đã kết thúc"); return; }
            from = "customer";
            name = s.customerName;
        }
        if (cid != null && s.cids.contains(cid)) {
            Log.info("Bỏ qua tin trùng cid trong phiên " + s.id);
            return;
        }
        addMessage(s, from, name, text, cid);
        persist(s);
    }

    private synchronized void typing(WebSocketConnection c, Map<String, Object> m) {
        Client cl = client(c);
        if (cl == null) return;
        boolean on = Boolean.TRUE.equals(m.get("typing"));
        if (cl.agent) {
            Session s = ownedSession(c, agents.get(cl.id), Json.str(m, "sessionId"));
            if (s != null) sendCustomer(s, Json.obj("type", "typing", "typing", on));
        } else {
            Session s = sessions.get(cl.id);
            if (s.status == Status.ACTIVE) sendAgentOf(s, Json.obj("type", "typing", "sessionId", s.id, "typing", on));
        }
    }

    /**
     * Báo "đã xem đến tin upTo". Kiểm tra quyền như gửi tin (nhân viên chỉ với phiên mình phụ trách),
     * upTo phải là id tin có thật (1..seq) và chỉ được TĂNG: giá trị nhỏ hơn/bằng cũ bị bỏ qua
     * (gói đến trễ hoặc client gửi lại sau khi kết nối lại).
     */
    private synchronized void seen(WebSocketConnection c, Map<String, Object> m) {
        Client cl = client(c);
        if (cl == null) return;
        Session s;
        if (cl.agent) {
            s = ownedSession(c, agents.get(cl.id), Json.str(m, "sessionId"));
            if (s == null) return;
        } else {
            s = sessions.get(cl.id);
        }
        Object raw = m.get("upTo");
        long upTo = raw instanceof Long ? (Long) raw : -1;
        if (upTo < 1 || upTo > s.seq) { error(c, "Mã tin đã xem không hợp lệ"); return; }
        long current = cl.agent ? s.seenByAgent : s.seenByCustomer;
        if (upTo <= current) return; // chỉ được tăng
        if (cl.agent) s.seenByAgent = upTo; else s.seenByCustomer = upTo;
        persist(s);
        Map<String, Object> ev = Json.obj("type", "seen", "sessionId", s.id, "by", cl.agent ? "agent" : "customer", "upTo", upTo);
        if (cl.agent) sendCustomer(s, ev); else sendAgentOf(s, ev);
    }

    private synchronized void endSession(WebSocketConnection c, Map<String, Object> m) {
        Client cl = client(c);
        if (cl == null) return;
        Session s;
        String by;
        if (cl.agent) {
            Agent a = agents.get(cl.id);
            s = ownedSession(c, a, Json.str(m, "sessionId"));
            if (s == null) return;
            by = a.name;
        } else {
            s = sessions.get(cl.id);
            if (s.status == Status.ENDED) return;
            by = s.customerName;
        }
        Agent a = s.agent == null ? null : agents.get(s.agent);
        queue.remove(s.id);
        if (a != null) a.sessions.remove(s.id);
        s.status = Status.ENDED;
        s.endedAt = System.currentTimeMillis();
        Log.info("KẾT THÚC phiên " + s.id + " bởi " + (cl.agent ? "nhân viên " + cl.id : "khách"));
        addMessage(s, "system", "Hệ thống", "Phiên chat đã kết thúc bởi " + by + ".", null);
        if (a != null) send(a.conn, Json.obj("type", "session_ended", "sessionId", s.id, "by", by));
        sendCustomer(s, statusMsg(s));
        persist(s);
        assignWaiting(); // có chỗ trống -> phân khách tiếp theo
        broadcastAgents();
    }

    private synchronized void rate(WebSocketConnection c, Map<String, Object> m) {
        Client cl = client(c);
        if (cl == null) return;
        if (cl.agent) { error(c, "Chỉ khách hàng được đánh giá"); return; }
        Session s = sessions.get(cl.id);
        long stars = Json.num(m, "stars", 0);
        if (s.status != Status.ENDED) { error(c, "Chỉ đánh giá sau khi phiên kết thúc"); return; }
        if (s.rating != 0) { error(c, "Bạn đã đánh giá phiên này"); return; }
        if (stars < 1 || stars > 5) { error(c, "Số sao phải từ 1 đến 5"); return; }
        String comment = Json.str(m, "comment");
        s.rating = (int) stars;
        s.ratingComment = comment == null ? "" : comment.trim().substring(0, Math.min(300, comment.trim().length()));
        Log.info("ĐÁNH GIÁ phiên " + s.id + ": " + stars + " sao");
        store.appendRating(Json.stringify(Json.obj("sessionId", s.id, "agent", s.agent, "customer", s.customerName,
                "stars", s.rating, "comment", s.ratingComment, "ts", System.currentTimeMillis())));
        persist(s);
        c.send(Json.stringify(Json.obj("type", "rated", "stars", s.rating)));
    }

    // ===================== PHÂN CÔNG =====================

    /**
     * Phân khách đầu hàng đợi cho nhân viên ONLINE có ít phiên nhất (tối đa MAX_PER_AGENT).
     * Gọi mỗi khi: có khách mới, nhân viên online, phiên kết thúc, chuyển phiên. Phải giữ khoá.
     */
    private void assignWaiting() {
        int assigned = 0;
        while (!queue.isEmpty()) {
            Agent best = null;
            for (Agent a : agents.values()) {
                if (a.online && a.sessions.size() < MAX_PER_AGENT
                        && (best == null || a.sessions.size() < best.sessions.size())) best = a;
            }
            if (best == null) break; // mọi nhân viên đều đủ khách hoặc offline
            Session s = sessions.get(queue.pollFirst());
            if (s == null || s.status != Status.WAITING) continue;
            s.status = Status.ACTIVE;
            s.agent = best.username;
            best.sessions.add(s.id);
            Log.info("PHÂN CÔNG phiên " + s.id + " (" + s.customerName + ") → " + best.username
                    + " (đang có " + best.sessions.size() + "/" + MAX_PER_AGENT + ")");
            addMessage(s, "system", "Hệ thống", best.name + " đã tiếp nhận yêu cầu của bạn.", null);
            send(best.conn, Json.obj("type", "session_start", "session", agentView(s)));
            sendCustomer(s, statusMsg(s));
            persist(s);
            assigned++;
        }
        broadcastQueue();
        if (assigned > 0) broadcastAgents();
    }

    /** Đưa các phiên của nhân viên lên ĐẦU hàng đợi (giữ nguyên thứ tự). Phải giữ khoá. */
    private void requeueFront(Agent a, String note) {
        List<String> list = new ArrayList<>(a.sessions);
        a.sessions.clear();
        for (int k = list.size() - 1; k >= 0; k--) {
            Session s = sessions.get(list.get(k));
            s.status = Status.WAITING;
            s.agent = null;
            queue.addFirst(s.id);
            addMessage(s, "system", "Hệ thống", note, null);
            persist(s);
        }
        if (!list.isEmpty()) Log.info("ĐƯA LÊN ĐẦU HÀNG ĐỢI " + list.size() + " phiên của " + a.username);
        assignWaiting();
    }

    private void checkAgentTimeouts() {
        synchronized (this) {
            long now = System.currentTimeMillis();
            for (Agent a : agents.values()) {
                if (!a.online && a.disconnectedAt > 0 && !a.sessions.isEmpty() && now - a.disconnectedAt > agentGraceMs) {
                    Log.warn("Nhân viên " + a.username + " mất kết nối quá " + agentGraceMs / 1000 + "s");
                    requeueFront(a, "Nhân viên mất kết nối, bạn được ưu tiên đưa lên đầu hàng đợi.");
                    broadcastAgents();
                }
            }
        }
    }

    // ===================== GỬI TIN / VIEW =====================

    /** Thêm tin vào lịch sử và gửi cho cả khách lẫn nhân viên phụ trách. Phải giữ khoá. */
    private void addMessage(Session s, String from, String name, String text, String cid) {
        Map<String, Object> msg = Json.obj("id", ++s.seq, "from", from, "name", name, "text", text,
                "ts", System.currentTimeMillis(), "cid", cid);
        s.messages.add(msg);
        if (cid != null) s.cids.add(cid);
        Map<String, Object> ev = Json.obj("type", "message", "sessionId", s.id, "message", msg);
        sendCustomer(s, ev);
        sendAgentOf(s, ev);
    }

    private void broadcastQueue() {
        int pos = 0;
        List<Object> items = new ArrayList<>();
        for (String sid : queue) {
            Session s = sessions.get(sid);
            pos++;
            items.add(Json.obj("sessionId", s.id, "name", s.customerName, "issue", s.issue, "since", s.createdAt));
            sendCustomer(s, statusMsg(s, pos));
        }
        Map<String, Object> ev = Json.obj("type", "queue", "items", items);
        for (Agent a : agents.values()) send(a.conn, ev);
    }

    private void sendQueueTo(Agent a) {
        List<Object> items = new ArrayList<>();
        for (String sid : queue) {
            Session s = sessions.get(sid);
            items.add(Json.obj("sessionId", s.id, "name", s.customerName, "issue", s.issue, "since", s.createdAt));
        }
        send(a.conn, Json.obj("type", "queue", "items", items));
    }

    private void broadcastAgents() {
        List<Object> list = new ArrayList<>();
        for (Agent a : agents.values())
            list.add(Json.obj("username", a.username, "name", a.name, "online", a.online, "load", a.sessions.size()));
        Map<String, Object> ev = Json.obj("type", "agents", "agents", list);
        for (Agent a : agents.values()) send(a.conn, ev);
    }

    private Map<String, Object> statusMsg(Session s) {
        int pos = 0, k = 0;
        for (String sid : queue) { k++; if (sid.equals(s.id)) pos = k; }
        return statusMsg(s, pos);
    }

    private Map<String, Object> statusMsg(Session s, int pos) {
        Agent a = s.agent == null ? null : agents.get(s.agent);
        return Json.obj("type", "status", "status", s.status.name().toLowerCase(), "position", pos,
                "agentName", a == null ? null : a.name, "agentOnline", a != null && a.online, "rating", s.rating);
    }

    private Map<String, Object> customerView(Session s) {
        Map<String, Object> v = statusMsg(s);
        v.remove("type");
        v.put("id", s.id);
        v.put("name", s.customerName);
        v.put("issue", s.issue);
        v.put("seenByAgent", s.seenByAgent);
        v.put("seenByCustomer", s.seenByCustomer);
        v.put("messages", s.messages);
        return v;
    }

    private Map<String, Object> agentView(Session s) {
        return Json.obj("id", s.id, "customerName", s.customerName, "issue", s.issue, "createdAt", s.createdAt,
                "customerOnline", s.customerConn != null, "seenByCustomer", s.seenByCustomer,
                "seenByAgent", s.seenByAgent, "messages", s.messages);
    }

    private void sendCustomer(Session s, Map<String, Object> ev) {
        if (s != null) send(s.customerConn, ev);
    }

    private void sendAgentOf(Session s, Map<String, Object> ev) {
        if (s.agent != null && s.status == Status.ACTIVE) send(agents.get(s.agent).conn, ev);
    }

    private static void send(WebSocketConnection c, Map<String, Object> ev) {
        if (c != null) c.send(Json.stringify(ev));
    }

    private static void error(WebSocketConnection c, String msg) {
        c.send(Json.stringify(Json.obj("type", "error", "message", msg)));
    }

    // ===================== KIỂM TRA QUYỀN =====================

    /** Kết nối đã gắn với một khách/nhân viên chưa (Client có id == null chỉ dùng đếm lần đăng nhập sai). */
    private static boolean identified(WebSocketConnection c) {
        return c.attachment instanceof Client && ((Client) c.attachment).id != null;
    }

    private Client client(WebSocketConnection c) {
        Object att = c.attachment;
        if (att instanceof Client && ((Client) att).monitor) {
            Log.warn("WS#" + c.id + " kết nối giám sát cố gửi lệnh chat -> từ chối");
            error(c, "Trang giám sát không được gửi lệnh chat");
            return null;
        }
        if (att instanceof Client && ((Client) att).id != null) return (Client) att;
        error(c, "Bạn chưa đăng nhập / chưa tham gia");
        return null;
    }

    private Agent requireAgent(WebSocketConnection c) {
        Client cl = client(c);
        if (cl == null) return null;
        if (!cl.agent) {
            Log.warn("WS#" + c.id + " khách cố gọi lệnh của nhân viên -> từ chối");
            error(c, "Không có quyền thực hiện lệnh này");
            return null;
        }
        return agents.get(cl.id);
    }

    /** Nhân viên chỉ được thao tác trên phiên ĐANG ACTIVE và DO MÌNH phụ trách. */
    private Session ownedSession(WebSocketConnection c, Agent a, String sid) {
        Session s = sid == null ? null : sessions.get(sid);
        if (a == null || s == null || s.status != Status.ACTIVE || !a.username.equals(s.agent)) {
            Log.warn("WS#" + c.id + " " + (a == null ? "?" : a.username) + " truy cập phiên " + safe(sid) + " không thuộc quyền -> từ chối");
            error(c, "Không có quyền với phiên này");
            return null;
        }
        return s;
    }

    private String who(WebSocketConnection c) {
        Object att = c.attachment;
        if (!(att instanceof Client) || ((Client) att).id == null) return "(chưa định danh)";
        Client cl = (Client) att;
        return cl.monitor ? "giám sát:" + cl.id : cl.agent ? "nv:" + cl.id : "khách:" + cl.id;
    }

    private static String clean(String s, int max) {
        if (s == null) return null;
        s = s.trim();
        return s.isEmpty() || s.length() > max ? null : s;
    }

    private static String safe(String s) {
        if (s == null) return "null";
        return s.length() > 30 ? s.substring(0, 30) + "…" : s;
    }

    // ===================== LƯU / NẠP =====================

    /** Chụp trạng thái phiên thành JSON (trong khoá) rồi giao luồng Store ghi file. */
    private void persist(Session s) {
        store.saveSession(s.id, Json.stringify(Json.obj("id", s.id, "customerToken", s.customerToken,
                "customerName", s.customerName, "issue", s.issue, "agent", s.agent, "status", s.status.name(),
                "createdAt", s.createdAt, "endedAt", s.endedAt, "rating", s.rating, "ratingComment", s.ratingComment,
                "seenByCustomer", s.seenByCustomer, "seenByAgent", s.seenByAgent,
                "messages", s.messages)));
    }

    @SuppressWarnings("unchecked")
    private void loadSessions() {
        List<Session> waiting = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (Map<String, Object> m : store.loadSessions()) {
            try {
                Session s = new Session();
                s.id = Json.str(m, "id");
                s.customerToken = Json.str(m, "customerToken");
                s.customerName = Json.str(m, "customerName");
                s.issue = Json.str(m, "issue");
                s.agent = Json.str(m, "agent");
                s.status = Status.valueOf(Json.str(m, "status"));
                s.createdAt = Json.num(m, "createdAt", 0);
                s.endedAt = Json.num(m, "endedAt", 0);
                s.rating = (int) Json.num(m, "rating", 0);
                s.seenByCustomer = Json.num(m, "seenByCustomer", 0); // file bản cũ không có -> 0
                s.seenByAgent = Json.num(m, "seenByAgent", 0);
                String rc = Json.str(m, "ratingComment");
                s.ratingComment = rc == null ? "" : rc;
                for (Object o : (List<Object>) m.get("messages")) {
                    Map<String, Object> msg = (Map<String, Object>) o;
                    s.messages.add(msg);
                    s.seq = Math.max(s.seq, Json.num(msg, "id", 0));
                    String cid = Json.str(msg, "cid");
                    if (cid != null) s.cids.add(cid);
                }
                s.seenByCustomer = Math.min(s.seenByCustomer, s.seq);
                s.seenByAgent = Math.min(s.seenByAgent, s.seq);
                sessions.put(s.id, s);
                sessionByToken.put(s.customerToken, s);
                Agent a = s.agent == null ? null : agents.get(s.agent);
                if (s.status == Status.ACTIVE && a != null) {
                    // nhân viên chưa kết nối lại: tính giờ chờ từ lúc server khởi động
                    a.sessions.add(s.id);
                    a.disconnectedAt = now;
                } else if (s.status != Status.ENDED) {
                    s.status = Status.WAITING;
                    s.agent = null;
                    waiting.add(s);
                }
            } catch (RuntimeException e) {
                Log.warn("Bỏ qua phiên lỗi khi nạp: " + e);
            }
        }
        waiting.sort((x, y) -> Long.compare(x.createdAt, y.createdAt));
        for (Session s : waiting) queue.addLast(s.id);
        Log.info("Đã nạp " + sessions.size() + " phiên từ đĩa (" + queue.size() + " đang chờ)");
    }
}
