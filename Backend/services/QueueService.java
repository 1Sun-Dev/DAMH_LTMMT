package services;

import configs.Config;
import entities.Agent;
import entities.Department;
import entities.Role;
import entities.Session;
import entities.SessionStatus;
import models.AgentModel;
import models.DepartmentModel;
import models.QueueModel;
import models.SessionModel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Hàng đợi: khách nào vào trước, giao cho nhân viên nào. */
public final class QueueService {
    private QueueService() {}

    /** Gọi mỗi khi có khách mới, có nhân viên vào trực, hoặc có người vừa trống chỗ. */
    public static void assignWaiting() {
        for (Department department : DepartmentModel.findAll()) {
            assignDepartment(department.id);
        }
        NotifyService.queues();
        NotifyService.agents();
        NotifyService.activeChats();
    }

    /** Phòng này có ai đang trực không. */
    public static boolean hasAgentOnline(String department) {
        for (Agent agent : AgentModel.findAll()) {
            if (isOnDuty(agent, department)) {
                return true;
            }
        }
        return false;
    }

    /** Đưa mọi khách của một nhân viên về đầu hàng đợi, vẫn đúng thứ tự cũ. */
    public static void returnCustomers(Agent agent, String textForCustomers) {
        List<String> sessionIds = new ArrayList<>(agent.sessionIds);
        // Chen từng người lên đầu, nên phải đi từ người cuối lên
        Collections.reverse(sessionIds);

        for (String sessionId : sessionIds) {
            Session session = SessionModel.findById(sessionId);
            returnToFront(session, session.department);
            ChatService.addSystemMessage(session, textForCustomers);
        }
        assignWaiting();
    }

    /** Gỡ khách khỏi nhân viên hiện tại rồi cho đứng đầu hàng của một phòng. */
    public static void returnToFront(Session session, String department) {
        Agent agent = AgentModel.findByUsername(session.agent);
        agent.sessionIds.remove(session.id);

        session.agent = null;
        session.status = SessionStatus.WAITING;
        session.department = department;
        QueueModel.addFirst(department, session.id);
    }

    private static void assignDepartment(String department) {
        for (String sessionId : QueueModel.findByDepartment(department)) {
            Agent agent = findFreeAgent(department);
            if (agent == null) {
                return;
            }

            Session session = SessionModel.findById(sessionId);
            // Khách đang mất mạng: vẫn giữ chỗ trong hàng, nhưng chưa giao để khỏi phí một suất
            if (session.customerConn != null) {
                assign(session, agent);
            }
        }
    }

    private static void assign(Session session, Agent agent) {
        QueueModel.remove(session.department, session.id);
        session.status = SessionStatus.ACTIVE;
        session.agent = agent.username;
        agent.sessionIds.add(session.id);
        // Vừa nhận khách thì không còn là người rảnh lâu nhất, kể cả khi chưa kịp nhắn
        agent.lastActiveAt = System.currentTimeMillis();

        ChatService.addSystemMessage(session, agent.name + " đã tiếp nhận yêu cầu của bạn.");
        NotifyService.sessionStart(session, null);
        NotifyService.status(session);
    }

    /** Người đang trực, còn chỗ, và rảnh nhất. */
    private static Agent findFreeAgent(String department) {
        Agent best = null;
        for (Agent agent : AgentModel.findAll()) {
            if (!isOnDuty(agent, department)) {
                continue;
            }
            if (isFull(agent)) {
                continue;
            }
            if (best == null || isFreer(agent, best)) {
                best = agent;
            }
        }
        return best;
    }

    /** Ai ít khách hơn thì rảnh hơn. Bằng nhau thì xét ai lâu rồi chưa nhắn tin. */
    private static boolean isFreer(Agent agent, Agent other) {
        int agentLoad = agent.sessionIds.size();
        int otherLoad = other.sessionIds.size();
        if (agentLoad != otherLoad) {
            return agentLoad < otherLoad;
        }
        return agent.lastActiveAt < other.lastActiveAt;
    }

    public static boolean isFull(Agent agent) {
        return agent.sessionIds.size() >= Config.maxSessionsPerAgent;
    }

    /** Đang trực = đang online và không tạm nghỉ. */
    private static boolean isOnDuty(Agent agent, String department) {
        if (agent.role != Role.AGENT) {
            return false;
        }
        if (!agent.online) {
            return false;
        }
        if (agent.paused) {
            return false;
        }
        return department.equals(agent.department);
    }
}
