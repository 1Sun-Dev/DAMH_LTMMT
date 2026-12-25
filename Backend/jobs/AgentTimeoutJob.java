package jobs;

import configs.Config;
import entities.Agent;
import models.AgentModel;
import services.QueueService;

/** Nhân viên mất kết nối quá lâu: trả khách của họ về đầu hàng đợi. */
final class AgentTimeoutJob {
    private AgentTimeoutJob() {}

    static void run() {
        for (Agent agent : AgentModel.findAll()) {
            if (isGone(agent)) {
                QueueService.returnCustomers(agent, "Nhân viên mất kết nối, bạn được ưu tiên đưa lên đầu hàng đợi.");
            }
        }
    }

    private static boolean isGone(Agent agent) {
        if (agent.online || agent.sessionIds.isEmpty()) {
            return false;
        }
        long offlineMs = System.currentTimeMillis() - agent.disconnectedAt;
        return offlineMs > Config.agentGraceMs;
    }
}
