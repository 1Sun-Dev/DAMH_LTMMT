package models;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Hàng đợi, mỗi phòng ban một hàng. Trong hàng là mã phiên của khách đang chờ. */
public final class QueueModel {
    /** mã phòng -> hàng đợi của phòng đó */
    private static final Map<String, Deque<String>> queues = new HashMap<>();

    private QueueModel() {}

    /** Danh sách đang chờ. Là bản sao, nên vừa duyệt vừa xóa khỏi hàng vẫn được. */
    public static List<String> findByDepartment(String department) {
        return new ArrayList<>(queueOf(department));
    }

    public static void addLast(String department, String sessionId) {
        queueOf(department).addLast(sessionId);
    }

    /** Chen lên đầu, cho khách đã chờ rồi mà phải chờ lại. */
    public static void addFirst(String department, String sessionId) {
        queueOf(department).addFirst(sessionId);
    }

    public static void remove(String department, String sessionId) {
        queueOf(department).remove(sessionId);
    }

    /** Đứng thứ mấy, tính từ 1. Không có trong hàng thì là 0. */
    public static int positionOf(String department, String sessionId) {
        int index = findByDepartment(department).indexOf(sessionId);
        return index + 1;
    }

    static void clear() {
        queues.clear();
    }

    private static Deque<String> queueOf(String department) {
        if (!queues.containsKey(department)) {
            queues.put(department, new ArrayDeque<>());
        }
        return queues.get(department);
    }
}
