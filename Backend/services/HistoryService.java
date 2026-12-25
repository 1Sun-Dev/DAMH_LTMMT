package services;

import configs.Config;
import constants.AppError;
import constants.Errors;
import entities.Session;
import entities.SessionStatus;
import models.DepartmentModel;
import models.SessionModel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Khách xem lại các cuộc chat cũ của mình. */
public final class HistoryService {
    private HistoryService() {}

    /** Các cuộc đã kết thúc của khách này ở một phòng, cũ trước mới sau. */
    public static List<Session> find(String username, String department) {
        if (!DepartmentModel.exists(department)) {
            throw new AppError(Errors.DEPARTMENT_INVALID);
        }

        List<Session> found = new ArrayList<>();
        for (Session session : SessionModel.findAll()) {
            if (isPast(session, username, department)) {
                found.add(session);
            }
        }
        found.sort(Comparator.comparingLong(session -> session.createdAt));
        return keepLatest(found);
    }

    private static boolean isPast(Session session, String username, String department) {
        if (session.status != SessionStatus.ENDED) {
            return false;
        }
        if (!username.equals(session.customer)) {
            return false;
        }
        return department.equals(session.department);
    }

    /** Khách chat lâu năm có rất nhiều cuộc cũ, gửi hết thì nặng. */
    private static List<Session> keepLatest(List<Session> sessions) {
        int start = Math.max(0, sessions.size() - Config.maxHistorySessions);
        return sessions.subList(start, sessions.size());
    }
}
