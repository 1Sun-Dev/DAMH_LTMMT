package services;

import constants.AppError;
import constants.Errors;
import entities.Agent;
import entities.Customer;
import entities.Role;
import models.AgentModel;
import models.CustomerModel;
import models.Database;
import net.WebSocketConnection;
import utils.PasswordUtil;
import utils.TokenUtil;

/**
 * Đăng nhập chung cho khách, nhân viên và quản lý; đăng ký; đăng xuất; vào lại bằng token.
 * Đăng nhập đúng chỉ trả về token và vai trò. Trang chat dùng token đó gọi "resume" để vào thật.
 */
public final class AuthService {
    private AuthService() {}

    /** Băm mật khẩu mất vài chục ms nên làm ở ngoài ổ khóa, để người khác không phải chờ. */
    public static void login(WebSocketConnection conn, String username, String password) {
        String savedHash;
        synchronized (Database.LOCK) {
            savedHash = findPasswordHash(username);
        }

        boolean correct = PasswordService.check(username, conn.ip, password, savedHash);
        if (!correct) {
            PasswordService.reportWrong(conn, username);
            return;
        }

        synchronized (Database.LOCK) {
            Agent agent = AgentModel.findByUsername(username);
            if (agent != null) {
                enterAsAgent(conn, agent);
            } else {
                Customer customer = CustomerModel.findByUsername(username);
                enterAsCustomer(conn, customer);
            }
        }
    }

    /** Chỉ khách tự đăng ký được. Xong thì vào luôn, không bắt đăng nhập lại. */
    public static void register(WebSocketConnection conn, String username, String name, String password) {
        // Băm ở ngoài ổ khóa vì chậm
        String hash = PasswordUtil.hash(password);

        synchronized (Database.LOCK) {
            if (isUsernameTaken(username)) {
                throw new AppError(Errors.USERNAME_TAKEN);
            }
            Customer customer = CustomerModel.create(username, name, hash);
            enterAsCustomer(conn, customer);
        }
    }

    /** Khách và nhân viên dùng chung một form đăng nhập, nên tên không được trùng giữa hai bảng. */
    static boolean isUsernameTaken(String username) {
        if (AgentModel.findByUsername(username) != null) {
            return true;
        }
        return CustomerModel.findByUsername(username) != null;
    }

    public static void logout(String username) {
        Agent agent = AgentModel.findByUsername(username);
        ConnectionService.signOut(agent, "Nhân viên đã đăng xuất, bạn được ưu tiên đưa lên đầu hàng đợi.");
    }

    /** Token có thể là của nhân viên hoặc của khách. Trả về false nếu token không dùng được. */
    public static boolean resume(WebSocketConnection conn, String token) {
        Agent agent = AgentModel.findByToken(token);
        if (agent != null) {
            ConnectionService.connectAgent(conn, agent);
            return true;
        }

        Customer customer = CustomerTokenService.find(token);
        if (customer != null) {
            ConnectionService.connectCustomer(conn, customer);
            return true;
        }

        return false;
    }

    private static void enterAsAgent(WebSocketConnection conn, Agent agent) {
        if (agent.disabled) {
            NotifyService.loginError(conn, Errors.ACCOUNT_DISABLED);
            return;
        }

        // Token cũ mất hiệu lực, nên nơi đăng nhập trước đó sẽ bị thoát ra
        String token = TokenUtil.newToken();
        AgentModel.setToken(agent, token);
        NotifyService.signedIn(conn, agent.role, token);
    }

    private static void enterAsCustomer(WebSocketConnection conn, Customer customer) {
        if (customer.isBlocked()) {
            NotifyService.loginError(conn, Errors.CUSTOMER_BLOCKED);
            return;
        }

        CustomerTokenService.issue(customer);
        CustomerModel.save();
        NotifyService.signedIn(conn, Role.CUSTOMER, customer.token);
    }

    /** Trả về null nếu không có tài khoản này. */
    private static String findPasswordHash(String username) {
        Agent agent = AgentModel.findByUsername(username);
        if (agent != null) {
            return agent.passwordHash;
        }
        Customer customer = CustomerModel.findByUsername(username);
        if (customer != null) {
            return customer.passwordHash;
        }
        return null;
    }
}
