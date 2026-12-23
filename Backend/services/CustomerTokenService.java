package services;

import configs.Config;
import entities.Customer;
import models.CustomerModel;
import utils.TokenUtil;

/** Vòng đời token của khách: cấp, gia hạn, tìm, hủy. */
public final class CustomerTokenService {
    private CustomerTokenService() {}

    public static void issue(Customer customer) {
        String token = TokenUtil.newToken();
        CustomerModel.setToken(customer, token);
        renew(customer);
    }

    /** Khách còn hoạt động thì tính lại hạn từ bây giờ. */
    public static void renew(Customer customer) {
        customer.tokenExpiresAt = System.currentTimeMillis() + Config.customerTokenMs;
    }

    /** Tìm khách theo token. Trả về null nếu token sai, đã hủy hoặc hết hạn. */
    public static Customer find(String token) {
        Customer customer = CustomerModel.findByToken(token);
        if (customer == null) {
            return null;
        }
        if (isExpired(customer)) {
            revoke(customer);
            CustomerModel.save();
            return null;
        }
        return customer;
    }

    /** Token mất hiệu lực ngay, kể cả khi ai đó đã chép được nó. */
    public static void revoke(Customer customer) {
        CustomerModel.setToken(customer, null);
        customer.tokenExpiresAt = 0;
    }

    /** Khách đang mở trang thì vẫn đang hoạt động, không tính là hết hạn. */
    private static boolean isExpired(Customer customer) {
        if (customer.conn != null) {
            return false;
        }
        return System.currentTimeMillis() >= customer.tokenExpiresAt;
    }
}
