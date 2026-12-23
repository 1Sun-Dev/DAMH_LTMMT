package models;

import entities.Agent;
import entities.Role;
import utils.Json;
import utils.JsonFile;
import utils.Log;
import utils.PasswordUtil;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bảng tài khoản nhân viên và quản lý, file agents.json. */
public final class AgentModel {
    /** username, tên, mật khẩu, phòng ban. Phải đổi trước khi chạy thật. */
    private static final String[][] DEMO_AGENTS = {
        {"nv1", "Nguyễn Văn An", "matkhau1", "tu-van"},
        {"nv2", "Trần Thị Bình", "matkhau2", "tu-van"},
        {"nv3", "Lê Minh Châu", "matkhau3", "ky-thuat"},
        {"nv4", "Phạm Quốc Dũng", "matkhau4", "thanh-toan"},
        {"nv5", "Hoàng Thu Hà", "matkhau5", "bao-hanh"},
        {"nv6", "Vũ Đức Khang", "matkhau6", "khieu-nai"},
    };

    /** username -> tài khoản */
    private static final Map<String, Agent> agents = new LinkedHashMap<>();
    /** token -> tài khoản đang đăng nhập */
    private static final Map<String, Agent> agentsByToken = new HashMap<>();
    private static Path file;

    private AgentModel() {}

    public static List<Agent> findAll() {
        return new ArrayList<>(agents.values());
    }

    public static Agent findByUsername(String username) {
        return agents.get(username);
    }

    public static Agent findByToken(String token) {
        return agentsByToken.get(token);
    }

    public static Agent create(String username, String name, String passwordHash, Role role, String department) {
        Agent agent = new Agent();
        agent.username = username;
        agent.name = name;
        agent.passwordHash = passwordHash;
        agent.role = role;
        agent.department = department;
        agents.put(username, agent);
        return agent;
    }

    /** Đổi token mới, token cũ mất hiệu lực. Truyền null để chỉ hủy token cũ. */
    public static void setToken(Agent agent, String token) {
        agentsByToken.remove(agent.token);
        agent.token = token;
        if (token != null) {
            agentsByToken.put(token, agent);
        }
    }

    public static void save() {
        List<Object> rows = new ArrayList<>();
        for (Agent agent : findAll()) {
            rows.add(toJson(agent));
        }
        JsonFile.save(file, rows);
    }

    static void load(Path dir) throws IOException {
        agents.clear();
        agentsByToken.clear();
        file = dir.resolve("agents.json");

        boolean hasRole = false;
        if (Files.exists(file)) {
            hasRole = readFile();
        }
        // Chưa có file, hoặc file từ bản chưa có role: thêm tài khoản demo để có quản lý mà đăng nhập
        if (!hasRole) {
            createDemo();
            save();
        }
    }

    /** Trả về false nếu là file cũ, chưa có cột role. */
    private static boolean readFile() throws IOException {
        boolean hasRole = false;
        for (Map<String, Object> row : Json.rows(JsonFile.read(file))) {
            String role = Json.str(row, "role");
            if (role != null) {
                hasRole = true;
            }
            fromJson(row, role);
        }
        return hasRole;
    }

    private static void createDemo() {
        for (String[] row : DEMO_AGENTS) {
            createDemoAccount(row[0], row[1], row[2], Role.AGENT, row[3]);
        }
        createDemoAccount("ql1", "Đỗ Mai Lan", "matkhauql1", Role.MANAGER, null);
        Log.warn("Đã tạo tài khoản demo, hãy đổi mật khẩu trước khi chạy thật");
    }

    private static void createDemoAccount(String username, String name, String password, Role role, String department) {
        if (agents.containsKey(username)) {
            return;
        }
        String hash = PasswordUtil.hash(password);
        create(username, name, hash, role, department);
    }

    private static Map<String, Object> toJson(Agent agent) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("username", agent.username);
        row.put("name", agent.name);
        row.put("password", agent.passwordHash);
        row.put("role", agent.role.name());
        row.put("department", agent.department);
        row.put("disabled", agent.disabled);
        return row;
    }

    private static void fromJson(Map<String, Object> row, String roleName) {
        Role role = Role.AGENT;
        if (roleName != null) {
            role = Role.valueOf(roleName);
        }

        String department = Json.str(row, "department");
        if (role == Role.AGENT && !DepartmentModel.exists(department)) {
            department = DepartmentModel.findDefault().id;
        }

        String username = Json.str(row, "username");
        String name = Json.str(row, "name");
        String hash = Json.str(row, "password");
        Agent agent = create(username, name, hash, role, department);
        agent.disabled = Json.bool(row, "disabled");
    }
}
