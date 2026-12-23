package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Session;
import chat.model.SessionStatus;
import chat.store.Store;
import chat.util.Json;
import chat.util.Log;
import java.util.ArrayList;
import java.util.List;

/** Hàng đợi và phân công: chọn khách nào, giao cho nhân viên nào. */
public final class Assignment {
    public static final int MAX_PER_AGENT = 3;

    private final ChatState state;
    private final Notifier notifier;
    private final Views views;
    private final Store store;

    public Assignment(ChatState state, Notifier notifier, Views views, Store store) {
        this.state = state;
        this.notifier = notifier;
        this.views = views;
        this.store = store;
    }

    /**
     * Phân khách đầu hàng đợi cho nhân viên ONLINE có ít phiên nhất (tối đa MAX_PER_AGENT).
     * Gọi mỗi khi: có khách mới, nhân viên online, phiên kết thúc, chuyển phiên. Phải giữ khoá.
     */
    public void assignWaiting() {
        int assigned = 0;
        while (!state.queue.isEmpty()) {
            Agent best = null;
            for (Agent a : state.agents.values()) {
                if (a.online && a.sessions.size() < MAX_PER_AGENT
                        && (best == null || a.sessions.size() < best.sessions.size())) best = a;
            }
            if (best == null) break; // mọi nhân viên đều đủ khách hoặc offline
            Session s = state.sessions.get(state.queue.pollFirst());
            if (s == null || s.status != SessionStatus.WAITING) continue;
            s.status = SessionStatus.ACTIVE;
            s.agent = best.username;
            best.sessions.add(s.id);
            Log.info("PHÂN CÔNG phiên " + s.id + " (" + s.customerName + ") → " + best.username
                    + " (đang có " + best.sessions.size() + "/" + MAX_PER_AGENT + ")");
            notifier.addMessage(s, "system", "Hệ thống", best.name + " đã tiếp nhận yêu cầu của bạn.", null);
            notifier.send(best.conn, Json.obj("type", "session_start", "session", views.agentView(s)));
            notifier.sendCustomer(s, views.statusMsg(s));
            store.sessions.save(s);
            assigned++;
        }
        notifier.broadcastQueue();
        if (assigned > 0) notifier.broadcastAgents();
    }

    /** Đưa các phiên của nhân viên lên ĐẦU hàng đợi (giữ nguyên thứ tự). Phải giữ khoá. */
    public void requeueFront(Agent a, String note) {
        List<String> list = new ArrayList<>(a.sessions);
        a.sessions.clear();
        for (int k = list.size() - 1; k >= 0; k--) {
            Session s = state.sessions.get(list.get(k));
            s.status = SessionStatus.WAITING;
            s.agent = null;
            state.queue.addFirst(s.id);
            notifier.addMessage(s, "system", "Hệ thống", note, null);
            store.sessions.save(s);
        }
        if (!list.isEmpty()) Log.info("ĐƯA LÊN ĐẦU HÀNG ĐỢI " + list.size() + " phiên của " + a.username);
        assignWaiting();
    }
}
