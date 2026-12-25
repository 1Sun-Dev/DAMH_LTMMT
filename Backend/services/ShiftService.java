package services;

import entities.Agent;
import entities.User;
import models.AgentModel;

/** Ca trực của nhân viên. */
public final class ShiftService {
    private ShiftService() {}

    /** Tạm nghỉ: không nhận khách mới, khách đang chat vẫn giữ. */
    public static void setPaused(User user, boolean paused) {
        Agent agent = AgentModel.findByUsername(user.id);
        agent.paused = paused;
        // Nhận khách lại thì có thể có người đang chờ sẵn. Tạm nghỉ thì mọi người cần biết phòng bớt một người.
        QueueService.assignWaiting();
    }
}
