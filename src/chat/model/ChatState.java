package chat.model;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Toàn bộ dữ liệu dùng chung trong RAM, đồng thời là Ổ KHOÁ DUY NHẤT của tầng nghiệp vụ.
 *
 * Mỗi kết nối có luồng đọc riêng nên nhiều luồng có thể vào nghiệp vụ cùng lúc. Mọi service chỉ được
 * đọc/ghi dữ liệu ở đây bên trong synchronized (state). KHÔNG tạo khoá riêng cho từng service:
 * hai khách có thể giành cùng một chỗ trống, hoặc hai luồng khoá chéo nhau gây treo.
 * Trong khoá chỉ làm việc nhanh: gửi tin là đẩy vào hàng đợi, ghi file giao cho luồng của store.
 */
public final class ChatState {
    public final Map<String, Agent> agents = new LinkedHashMap<>();        // username -> Agent
    public final Map<String, Agent> agentByToken = new HashMap<>();
    public final Map<String, Session> sessions = new HashMap<>();          // mã phiên -> Session
    public final Map<String, Session> sessionByToken = new HashMap<>();
    public final Deque<String> queue = new ArrayDeque<>();                 // mã phiên đang chờ
}
