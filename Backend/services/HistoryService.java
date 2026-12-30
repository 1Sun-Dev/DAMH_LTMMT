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

/** Xem lại các cuộc chat cũ của một khách. */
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
        return keepLatest(found, Config.maxHistorySessions);
    }

    /**
     * Cho nhân viên đang tiếp khách: mọi cuộc khác của khách đó, ở mọi phòng, kể cả cuộc còn đang mở,
     * để khách khỏi kể lại từ đầu. Quyền xem đã được kiểm tra khi tìm ra session.
     */
    public static List<Session> findForStaff(Session session) {
        List<Session> others = new ArrayList<>();
        // Phiên từ bản cũ không có tài khoản khách, nên không biết còn cuộc nào khác
        if (session.customer == null) {
            return others;
        }
        for (Session other : SessionModel.findByCustomer(session.customer)) {
            if (other != session) {
                others.add(other);
            }
        }
        return keepLatest(others, Config.maxStaffHistorySessions);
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
    private static List<Session> keepLatest(List<Session> sessions, int limit) {
        int start = Math.max(0, sessions.size() - limit);
        return sessions.subList(start, sessions.size());
    }
}
