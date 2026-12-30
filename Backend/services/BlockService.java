package services;

import constants.AppError;
import constants.Errors;
import entities.Customer;
import entities.User;
import models.CustomerModel;
import net.WebSocketConnection;
import java.util.ArrayList;
import java.util.List;

/** Chặn khách spam: đóng mọi cuộc chat, đá ra ngay, và không cho đăng nhập lại tới khi được bỏ chặn. */
public final class BlockService {
    private static final int ACCOUNT_BLOCKED = 4001;

    private BlockService() {}

    public static void block(User user, String username, String reason) {
        Customer customer = find(username);
        customer.blockedAt = System.currentTimeMillis();
        customer.blockReason = reason;

        WebSocketConnection conn = customer.conn;
        CustomerService.signOut(customer, "quản lý");
        AuditService.write(user, "Chặn khách " + customer.name + " (" + username + "): " + reason);
        if (conn == null) {
            return;
        }
        NotifyService.loggedOut(conn, Errors.CUSTOMER_BLOCKED);
        conn.close(ACCOUNT_BLOCKED, "Tài khoản bị chặn");
    }

    public static void unblock(User user, String username) {
        Customer customer = find(username);
        customer.blockedAt = 0;
        customer.blockReason = "";
        CustomerModel.save();
        AuditService.write(user, "Bỏ chặn khách " + customer.name + " (" + username + ")");
    }

    public static List<Customer> findBlocked() {
        List<Customer> blocked = new ArrayList<>();
        for (Customer customer : CustomerModel.findAll()) {
            if (customer.isBlocked()) {
                blocked.add(customer);
            }
        }
        return blocked;
    }

    private static Customer find(String username) {
        Customer customer = CustomerModel.findByUsername(username);
        if (customer == null) {
            throw new AppError(Errors.CUSTOMER_INVALID);
        }
        return customer;
    }
}
