package services;

import constants.AppError;
import constants.Errors;
import entities.Agent;
import entities.Department;
import entities.Role;
import entities.Session;
import entities.SessionStatus;
import entities.User;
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

    /**
     * Nhân viên tự chọn một khách đang chờ, không cần đúng thứ tự.
     * Cố ý không xét isFull: giới hạn chỉ dành cho máy tự giao, còn đây là người ta chủ động nhận thêm.
     * Nhờ vậy hàng đợi vẫn được xử lý mà không phải đóng cuộc chat nào.
     */
    public static void pick(User user, String sessionId) {
        Agent agent = AgentModel.findByUsername(user.id);
        Session session = SessionModel.findById(sessionId);
        checkPick(agent, session);

        assign(session, agent);
        SessionModel.save();
        // Người đứng sau vừa lên một bậc, nên phải báo lại hàng đợi
        assignWaiting();
    }

    private static void checkPick(Agent agent, Session session) {
        if (session == null) {
            throw new AppError(Errors.NOT_IN_QUEUE);
        }
        if (session.status != SessionStatus.WAITING) {
            throw new AppError(Errors.NOT_IN_QUEUE);
        }
        if (!session.department.equals(agent.department)) {
            throw new AppError(Errors.NOT_YOUR_SESSION);
        }
        if (agent.paused) {
            throw new AppError(Errors.YOU_ARE_PAUSED);
        }
        if (session.customerConn == null) {
            throw new AppError(Errors.CUSTOMER_OFFLINE);
        }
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
        session.waitingSince = System.currentTimeMillis();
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
        session.agentSince = session.lastMessageId;
        if (session.acceptedAt == 0) {
            session.acceptedAt = System.currentTimeMillis();
        }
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
        return agent.sessionIds.size() >= agent.maxSessions;
    }

    /** Đang trực = đang online, không tạm nghỉ, và không bị bắt đổi mật khẩu. */
    private static boolean isOnDuty(Agent agent, String department) {
        if (agent.role != Role.AGENT) {
            return false;
        }
        if (!agent.online) {
            return false;
        }
        if (agent.paused || agent.mustChangePassword) {
            return false;
        }
        return department.equals(agent.department);
    }
}
