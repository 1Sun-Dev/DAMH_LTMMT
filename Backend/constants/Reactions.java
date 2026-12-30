package constants;

import java.util.Set;

/** Sáu cảm xúc được thả vào tin nhắn. Server chỉ lưu tên, giao diện tự đổi ra hình (frontend/src/utils/reactions.js). */
public final class Reactions {
    private static final Set<String> NAMES = Set.of("heart", "like", "haha", "wow", "sad", "angry");

    private Reactions() {}

    public static boolean isValid(String name) {
        return NAMES.contains(name);
    }
}
