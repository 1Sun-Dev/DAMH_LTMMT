package services;

import configs.Config;
import constants.AppError;
import constants.Errors;
import entities.Session;
import entities.SessionStatus;
import entities.User;
import models.SessionModel;
import utils.TextUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Quản lý tra cứu cuộc chat đã kết thúc: tìm theo khách, phòng, nhân viên, ngày rồi mở ra đọc. */
public final class RecordService {
    /** Điều kiện tìm. Trường nào null (hoặc "") thì không xét. */
    public static final class Filter {
        public String text;
        public String department;
        public String agent;
        /** Mốc thời gian tính bằng ms: từ lúc nào, tới trước lúc nào. */
        public long from;
        public long before;
    }

    private RecordService() {}

    /** Mọi cuộc khớp điều kiện, mới trước cũ sau. */
    public static List<Session> search(Filter filter) {
        String word = TextUtil.plain(filter.text);
        List<Session> found = new ArrayList<>();
        for (Session session : SessionModel.findAll()) {
            if (matches(session, filter, word)) {
                found.add(session);
            }
        }
        Comparator<Session> oldFirst = Comparator.comparingLong(session -> session.createdAt);
        found.sort(oldFirst.reversed());
        return found;
    }

    /** Nhiều kết quả quá thì chỉ gửi phần đầu, quản lý lọc hẹp lại để thấy phần còn lại. */
    public static List<Session> firstPage(List<Session> found) {
        int end = Math.min(found.size(), Config.maxSearchResults);
        return found.subList(0, end);
    }

    public static Session open(User user, String sessionId) {
        Session session = SessionModel.findById(sessionId);
        if (session == null || session.status != SessionStatus.ENDED) {
            throw new AppError(Errors.RECORD_NOT_FOUND);
        }
        AuditService.write(user, "Đọc lại cuộc chat đã kết thúc của khách " + session.customerName);
        return session;
    }

    private static boolean matches(Session session, Filter filter, String word) {
        if (session.status != SessionStatus.ENDED) {
            return false;
        }
        if (session.createdAt < filter.from || session.createdAt >= filter.before) {
            return false;
        }
        if (filter.department != null && !filter.department.equals(session.department)) {
            return false;
        }
        if (filter.agent != null && !filter.agent.equals(session.agent)) {
            return false;
        }
        return hasWord(session, word);
    }

    /** Tìm trong tên khách, tên đăng nhập và vấn đề khách nêu. Gõ không dấu cũng ra. */
    private static boolean hasWord(Session session, String word) {
        if (TextUtil.plain(session.customerName).contains(word)) {
            return true;
        }
        if (TextUtil.plain(session.customer).contains(word)) {
            return true;
        }
        return TextUtil.plain(session.issue).contains(word);
    }
}
