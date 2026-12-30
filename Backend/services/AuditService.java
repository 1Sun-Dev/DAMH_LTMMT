package services;

import configs.Config;
import entities.Agent;
import entities.User;
import models.AgentModel;
import models.AuditModel;
import java.util.List;

/** Nhật ký thao tác của quản lý, để sau này trả lời được "ai đã khóa tài khoản này". */
public final class AuditService {
    private AuditService() {}

    /** Gọi sau khi việc đã làm xong, nên việc bị từ chối không nằm trong nhật ký. */
    static void write(User user, String text) {
        Agent agent = AgentModel.findByUsername(user.id);
        AuditModel.add(agent.username, agent.name, text);
    }

    public static List<Object> findLatest() {
        return AuditModel.findLatest(Config.maxAuditShown);
    }
}
