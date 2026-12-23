package chat.store;

import chat.model.Agent;
import chat.security.PasswordUtil;
import chat.util.Json;
import chat.util.Log;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Đọc tài khoản nhân viên từ data/agents.json (mật khẩu đã băm). */
public final class AgentStore {
    private final Path file;

    AgentStore(Path file) { this.file = file; }

    /** Nếu chưa có file thì tạo 2 tài khoản demo. */
    @SuppressWarnings("unchecked")
    public List<Agent> loadOrCreate() throws IOException {
        if (!Files.exists(file)) createDemo();
        List<Agent> out = new ArrayList<>();
        for (Object o : (List<Object>) Json.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8))) {
            Map<String, Object> a = (Map<String, Object>) o;
            out.add(new Agent(Json.str(a, "username"), Json.str(a, "name"), Json.str(a, "password")));
        }
        return out;
    }

    private void createDemo() throws IOException {
        List<Object> demo = new ArrayList<>();
        demo.add(Json.obj("username", "nv1", "name", "Nguyễn Văn An", "password", PasswordUtil.hash("matkhau1")));
        demo.add(Json.obj("username", "nv2", "name", "Trần Thị Bình", "password", PasswordUtil.hash("matkhau2")));
        Files.write(file, Json.stringify(demo).getBytes(StandardCharsets.UTF_8));
        Log.info("Đã tạo 2 tài khoản demo trong " + file);
    }
}
