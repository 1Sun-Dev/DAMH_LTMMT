package services;

import constants.AppError;
import constants.Errors;
import entities.Agent;
import entities.Session;
import entities.SessionStatus;
import models.AgentModel;
import models.RatingModel;
import models.SessionModel;

/** Khách chấm sao sau khi phiên kết thúc. */
public final class RatingService {
    private RatingService() {}

    public static void rate(Session session, int stars, String comment) {
        checkCanRate(session);

        session.rating = stars;
        session.ratingComment = comment;
        SessionModel.save(session);
        RatingModel.add(session);

        addToAgent(session);
        NotifyService.agents();
    }

    /** Cộng dồn để tính điểm trung bình của nhân viên. */
    public static void addToAgent(Session session) {
        Agent agent = AgentModel.findByUsername(session.agent);
        if (agent == null) {
            return;
        }
        agent.ratingSum = agent.ratingSum + session.rating;
        agent.ratingCount = agent.ratingCount + 1;
    }

    private static void checkCanRate(Session session) {
        if (session.status != SessionStatus.ENDED) {
            throw new AppError(Errors.CANNOT_RATE);
        }
        if (session.agent == null) {
            throw new AppError(Errors.CANNOT_RATE);
        }
        if (session.rating != 0) {
            throw new AppError(Errors.ALREADY_RATED);
        }
    }
}
