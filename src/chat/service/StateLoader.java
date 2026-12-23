package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.model.Session;
import chat.model.SessionStatus;
import chat.store.Store;
import chat.util.Log;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Khôi phục dữ liệu từ đĩa vào ChatState khi server khởi động. */
public final class StateLoader {
    private StateLoader() {}

    public static ChatState load(Store store) throws IOException {
        ChatState state = new ChatState();
        for (Agent a : store.agents.loadOrCreate()) state.agents.put(a.username, a);

        List<Session> waiting = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (Session s : store.sessions.loadAll()) {
            state.sessions.put(s.id, s);
            if (s.customerToken != null) state.sessionByToken.put(s.customerToken, s);
            Agent a = s.agent == null ? null : state.agents.get(s.agent);
            if (s.status == SessionStatus.ACTIVE && a != null) {
                // nhân viên chưa kết nối lại: tính giờ chờ từ lúc server khởi động
                a.sessions.add(s.id);
                a.disconnectedAt = now;
            } else if (s.status != SessionStatus.ENDED) {
                s.status = SessionStatus.WAITING;
                s.agent = null;
                waiting.add(s);
            }
        }
        waiting.sort((x, y) -> Long.compare(x.createdAt, y.createdAt));
        for (Session s : waiting) state.queue.addLast(s.id);
        Log.info("Đã nạp " + state.sessions.size() + " phiên từ đĩa (" + state.queue.size() + " đang chờ)");
        return state;
    }
}
