package models;

import entities.Customer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import utils.Json;
import utils.PasswordUtil;

/** Bảng tài khoản khách: bảng customers trong db.json. */
public final class CustomerModel {
    /** username, tên, mật khẩu. Phải đổi trước khi chạy thật. */
    private static final String[][] DEMO_CUSTOMERS = {
        {"khach1", "Lan", "matkhau1"},
        {"khach2", "Minh", "matkhau2"},
    };

    /** username -> tài khoản */
    private static final Map<String, Customer> customers = new LinkedHashMap<>();
    /** token -> tài khoản đang đăng nhập */
    private static final Map<String, Customer> customersByToken = new HashMap<>();

    private CustomerModel() {}

    public static List<Customer> findAll() {
        return new ArrayList<>(customers.values());
    }

    public static Customer findByUsername(String username) {
        return customers.get(username);
    }

    public static Customer findByToken(String token) {
        return customersByToken.get(token);
    }

    public static Customer create(String username, String name, String passwordHash) {
        Customer customer = new Customer();
        customer.username = username;
        customer.name = name;
        customer.passwordHash = passwordHash;
        customers.put(username, customer);
        return customer;
    }

    /** Đổi token mới, token cũ mất hiệu lực. Truyền null để chỉ hủy token cũ. */
    public static void setToken(Customer customer, String token) {
        customersByToken.remove(customer.token);
        customer.token = token;
        if (token != null) {
            customersByToken.put(token, customer);
        }
    }

    public static void save() {
        Database.save();
    }

    static List<Object> toJson() {
        List<Object> rows = new ArrayList<>();
        for (Customer customer : customers.values()) {
            rows.add(toJson(customer));
        }
        return rows;
    }

    static void load(Object rows) {
        customers.clear();
        customersByToken.clear();
        // Chạy lần đầu: tạo sẵn khách demo để khỏi phải đăng ký lúc trình bày
        if (rows == null) {
            createDemo();
            return;
        }

        for (Map<String, Object> row : Json.rows(rows)) {
            fromJson(row);
        }
    }

    private static void createDemo() {
        for (String[] row : DEMO_CUSTOMERS) {
            String hash = PasswordUtil.hash(row[2]);
            create(row[0], row[1], hash);
        }
    }

    private static Map<String, Object> toJson(Customer customer) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("username", customer.username);
        row.put("name", customer.name);
        row.put("password", customer.passwordHash);
        row.put("token", customer.token);
        row.put("tokenExpiresAt", customer.tokenExpiresAt);
        row.put("sessionId", customer.sessionId);
        row.put("phone", customer.phone);
        row.put("email", customer.email);
        row.put("avatar", customer.avatar);
        row.put("blockedAt", customer.blockedAt);
        row.put("blockReason", customer.blockReason);
        return row;
    }

    private static String textOrEmpty(Map<String, Object> row, String key) {
        String text = Json.str(row, key);
        if (text == null) {
            return "";
        }
        return text;
    }

    private static void fromJson(Map<String, Object> row) {
        String username = Json.str(row, "username");
        String name = Json.str(row, "name");
        String hash = Json.str(row, "password");
        Customer customer = create(username, name, hash);
        customer.tokenExpiresAt = Json.num(row, "tokenExpiresAt", 0);
        customer.sessionId = Json.str(row, "sessionId");
        customer.phone = textOrEmpty(row, "phone"); // dữ liệu bản cũ chưa có cột này
        customer.email = textOrEmpty(row, "email");
        customer.avatar = Json.str(row, "avatar");
        customer.blockedAt = Json.num(row, "blockedAt", 0);
        customer.blockReason = textOrEmpty(row, "blockReason");
        setToken(customer, Json.str(row, "token"));
    }
}
