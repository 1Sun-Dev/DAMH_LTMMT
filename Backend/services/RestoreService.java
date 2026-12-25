package services;

import entities.Agent;
import entities.Session;
import entities.SessionStatus;
import models.AgentModel;
import models.QueueModel;
import models.SessionModel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Server vừa bật lại: xếp các phiên đang dở về đúng nhân viên hoặc đúng hàng đợi. */
public final class RestoreService {
    private RestoreService() {}

    public static void restore() {
        List<Session> waiting = new ArrayList<>();
        for (Session session : SessionModel.findAll()) {
            // Lúc này chưa khách nào kết nối lại, tính giờ chờ từ bây giờ
            session.customerLeftAt = System.currentTimeMillis();
            session.lastMessageAt = System.currentTimeMillis();
            restoreRating(session);
            restoreAgent(session);
            if (session.status == SessionStatus.WAITING) {
                waiting.add(session);
            }
        }

        // Ai đến trước đứng trước
        waiting.sort(Comparator.comparingLong(session -> session.createdAt));
        for (Session session : waiting) {
            QueueModel.addLast(session.department, session.id);
        }
    }

    private static void restoreRating(Session session) {
        if (session.rating > 0) {
            RatingService.addToAgent(session);
        }
    }

    private static void restoreAgent(Session session) {
        if (session.status != SessionStatus.ACTIVE) {
            return;
        }

        Agent agent = AgentModel.findByUsername(session.agent);
        if (agent == null) {
            session.status = SessionStatus.WAITING;
            session.agent = null;
            return;
        }
        agent.sessionIds.add(session.id);
        agent.disconnectedAt = System.currentTimeMillis();
    }
}
