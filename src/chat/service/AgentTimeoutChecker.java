package chat.service;

import chat.model.Agent;
import chat.model.ChatState;
import chat.util.Log;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Mỗi giây tìm nhân viên mất kết nối quá hạn để trả khách của họ về đầu hàng đợi. */
public final class AgentTimeoutChecker {
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "kiem-tra-nv");
        t.setDaemon(true);
        return t;
    });
    private final ChatState state;
    private final Notifier notifier;
    private final Assignment assignment;
    private final long agentGraceMs;

    public AgentTimeoutChecker(ChatState state, Notifier notifier, Assignment assignment, long agentGraceMs) {
        this.state = state;
        this.notifier = notifier;
        this.assignment = assignment;
        this.agentGraceMs = agentGraceMs;
    }

    public void start() { timer.scheduleAtFixedRate(this::check, 1, 1, TimeUnit.SECONDS); }

    public void stop() { timer.shutdownNow(); }

    private void check() {
        synchronized (state) {
            long now = System.currentTimeMillis();
            for (Agent a : state.agents.values()) {
                if (!a.online && a.disconnectedAt > 0 && !a.sessions.isEmpty() && now - a.disconnectedAt > agentGraceMs) {
                    Log.warn("Nhân viên " + a.username + " mất kết nối quá " + agentGraceMs / 1000 + "s");
                    assignment.requeueFront(a, "Nhân viên mất kết nối, bạn được ưu tiên đưa lên đầu hàng đợi.");
                    notifier.broadcastAgents();
                }
            }
        }
    }
}
