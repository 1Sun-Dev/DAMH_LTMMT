package services;

import constants.AppError;
import constants.Errors;
import entities.Customer;
import entities.EndReason;
import entities.Session;
import models.CustomerModel;
import models.DepartmentModel;
import models.QueueModel;
import models.SessionModel;
import utils.TokenUtil;
import java.util.List;

/** Khách vào hàng đợi và khách thoát. */
public final class CustomerService {
    private CustomerService() {}

    /** Mỗi phòng khách chỉ có một cuộc chat đang mở, nhưng được mở ở nhiều phòng cùng lúc. */
    public static void join(String username, String issue, String departmentInput) {
        Customer customer = CustomerModel.findByUsername(username);
        String department = chooseDepartment(departmentInput);
        if (SessionModel.findOpenIn(username, department) != null) {
            throw new AppError(Errors.SESSION_OPEN);
        }

        Session session = createSession(customer, issue, department);
        customer.sessionId = session.id;
        CustomerModel.save();
        QueueModel.addLast(department, session.id);

        NotifyService.joined(session);
        ChatService.addSystemMessage(session, "Bạn đã vào hàng đợi.");
        ChatService.addIssueMessage(session);
        QueueService.assignWaiting();
        // Hỏi bot sau khi đã thử giao khách: có nhân viên rảnh nhận ngay thì bot không chen vào
        BotService.replyIfWaiting(session, issue);
    }

    /** Khách bấm Thoát. */
    public static void leave(String username) {
        Customer customer = CustomerModel.findByUsername(username);
        signOut(customer, customer.name);
    }

    /** Kết thúc mọi cuộc chat và hủy token, để người dùng máy sau không vào lại được. Dùng chung với lúc bị chặn. */
    static void signOut(Customer customer, String closedBy) {
        closeAll(SessionModel.findOpen(customer.username), closedBy);

        CustomerTokenService.revoke(customer);
        customer.sessionId = null;
        // Bị chặn lúc đang offline thì không có kết nối nào
        if (customer.conn != null) {
            customer.conn.user = null;
        }
        customer.conn = null;
        CustomerModel.save();
    }

    private static void closeAll(List<Session> sessions, String closedBy) {
        // Bỏ kết nối trước. Nếu không, đóng cuộc này xong hàng đợi có thể giao nhân viên cho cuộc sắp đóng tiếp theo
        for (Session session : sessions) {
            session.customerConn = null;
        }
        for (Session session : sessions) {
            SessionService.close(session, EndReason.ENDED, closedBy);
        }
    }

    private static String chooseDepartment(String input) {
        if (input == null) {
            return DepartmentModel.findDefault().id;
        }
        if (!DepartmentModel.isVisible(input)) {
            throw new AppError(Errors.DEPARTMENT_INVALID);
        }
        return input;
    }

    private static Session createSession(Customer customer, String issue, String department) {
        Session session = new Session();
        session.id = TokenUtil.newId();
        session.customer = customer.username;
        session.customerName = customer.name;
        session.issue = issue;
        session.department = department;
        session.createdAt = System.currentTimeMillis();
        session.waitingSince = session.createdAt;
        session.customerConn = customer.conn;

        SessionModel.add(session);
        return session;
    }
}
