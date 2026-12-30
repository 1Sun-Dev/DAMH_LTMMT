package services;

import constants.AppError;
import constants.Errors;
import entities.Agent;
import entities.Customer;
import entities.Role;
import entities.Session;
import entities.User;
import models.AgentModel;
import models.CustomerModel;
import models.Database;
import models.MediaModel;
import models.SessionModel;
import net.WebSocketConnection;
import utils.PasswordUtil;
import utils.TokenUtil;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Trang profile: đổi họ tên, số điện thoại, email, mật khẩu, ảnh đại diện. Dùng chung cho cả 3 vai trò.
 * Khách và nhân viên nằm ở hai bảng khác nhau, nên mỗi việc đều tách hai nhánh theo role lấy từ server.
 */
public final class ProfileService {
    private ProfileService() {}

    /** Thông tin profile của chính người đó, gửi kèm lúc đăng nhập và sau mỗi lần lưu. */
    public static Map<String, Object> view(User user) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("username", user.id);
        if (user.role == Role.CUSTOMER) {
            Customer customer = CustomerModel.findByUsername(user.id);
            view.put("name", customer.name);
            view.put("phone", customer.phone);
            view.put("email", customer.email);
            view.put("avatar", customer.avatar);
        } else {
            Agent agent = AgentModel.findByUsername(user.id);
            view.put("name", agent.name);
            view.put("phone", agent.phone);
            view.put("email", agent.email);
            view.put("avatar", agent.avatar);
            view.put("department", agent.department);
        }
        return view;
    }

    /** Lưu họ tên, số điện thoại, email (controller đã làm sạch). Người liên quan thấy tên mới ngay. */
    public static void update(User user, WebSocketConnection conn, String name, String phone, String email) {
        if (user.role == Role.CUSTOMER) {
            Customer customer = CustomerModel.findByUsername(user.id);
            customer.name = name;
            customer.phone = phone;
            customer.email = email;
            CustomerModel.save();
            renameInOpenSessions(customer);
        } else {
            Agent agent = AgentModel.findByUsername(user.id);
            agent.name = name;
            agent.phone = phone;
            agent.email = email;
            AgentModel.save();
        }
        NotifyService.profileSaved(conn, view(user));
        tellOthers(user);
    }

    /**
     * Đổi mật khẩu. Phải đúng mật khẩu hiện tại, sai nhiều lần thì bị chặn như lúc đăng nhập.
     * Đổi xong cấp token mới: nơi khác đang giữ token cũ (máy quên đăng xuất) không vào lại được nữa.
     * Băm mật khẩu chậm nên làm ngoài ổ khóa (route khai báo bằng onSlow).
     */
    public static void changePassword(User user, WebSocketConnection conn, String oldPassword, String newPassword) {
        String savedHash;
        synchronized (Database.LOCK) {
            savedHash = passwordHashOf(user);
        }
        boolean correct = PasswordService.check(user.id, conn.ip, oldPassword, savedHash);
        if (!correct) {
            throw new AppError(Errors.OLD_PASSWORD_WRONG);
        }
        if (oldPassword.equals(newPassword)) {
            throw new AppError(Errors.PASSWORD_SAME);
        }
        String newHash = PasswordUtil.hash(newPassword);

        synchronized (Database.LOCK) {
            String token = savePassword(user, newHash);
            NotifyService.passwordChanged(conn, token);
            // Nhân viên vừa bị bắt đổi mật khẩu thì từ giờ mới tính là đang trực
            QueueService.assignWaiting();
        }
    }

    /** Ảnh đại diện mới đã được MediaService kiểm tra và cất. Ảnh cũ thì xóa luôn cho đỡ tốn ổ đĩa. */
    public static void setAvatar(User user, WebSocketConnection conn, String avatarId) {
        String old = avatarOf(user);
        if (user.role == Role.CUSTOMER) {
            CustomerModel.findByUsername(user.id).avatar = avatarId;
            CustomerModel.save();
        } else {
            AgentModel.findByUsername(user.id).avatar = avatarId;
            AgentModel.save();
        }
        if (old != null) {
            MediaModel.remove(old);
        }
        NotifyService.profileSaved(conn, view(user));
        tellOthers(user);
    }

    /** Bỏ ảnh, quay về chữ cái đầu. */
    public static void removeAvatar(User user, WebSocketConnection conn) {
        setAvatar(user, conn, null);
    }

    static String avatarOf(User user) {
        if (user.role == Role.CUSTOMER) {
            return CustomerModel.findByUsername(user.id).avatar;
        }
        return AgentModel.findByUsername(user.id).avatar;
    }

    /** Tên khách được chép vào phiên lúc tạo; đổi tên thì sửa luôn ở các cuộc còn mở để nhân viên thấy tên mới. */
    private static void renameInOpenSessions(Customer customer) {
        for (Session session : SessionModel.findOpen(customer.username)) {
            session.customerName = customer.name;
        }
        SessionModel.save();
    }

    /**
     * Báo cho người đang làm việc cùng: khách đổi thì nhân viên đang chat với khách đó thấy;
     * nhân viên đổi thì khách của họ và đồng nghiệp thấy. Quản lý luôn thấy qua danh sách của mình.
     */
    static void tellOthers(User user) {
        if (user.role == Role.CUSTOMER) {
            for (Session session : SessionModel.findOpen(user.id)) {
                NotifyService.customerProfile(session);
            }
        } else {
            Agent agent = AgentModel.findByUsername(user.id);
            for (String sessionId : agent.sessionIds) {
                NotifyService.status(SessionModel.findById(sessionId));
            }
            NotifyService.agents();
        }
        NotifyService.activeChats();
    }

    private static String passwordHashOf(User user) {
        if (user.role == Role.CUSTOMER) {
            return CustomerModel.findByUsername(user.id).passwordHash;
        }
        return AgentModel.findByUsername(user.id).passwordHash;
    }

    /** Lưu mật khẩu mới, đổi token, trả về token mới cho trình duyệt cất lại. */
    private static String savePassword(User user, String newHash) {
        if (user.role == Role.CUSTOMER) {
            Customer customer = CustomerModel.findByUsername(user.id);
            customer.passwordHash = newHash;
            CustomerTokenService.issue(customer);
            CustomerModel.save();
            return customer.token;
        }
        Agent agent = AgentModel.findByUsername(user.id);
        agent.passwordHash = newHash;
        agent.mustChangePassword = false;
        String token = TokenUtil.newToken();
        AgentModel.setToken(agent, token);
        AgentModel.save();
        return token;
    }
}
