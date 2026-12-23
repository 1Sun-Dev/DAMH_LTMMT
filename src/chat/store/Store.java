package chat.store;

import java.io.IOException;
import java.nio.file.Path;

/** Cửa vào tầng lưu trữ: gom ba kho dữ liệu trong thư mục data/ và luồng ghi dùng chung. */
public final class Store {
    private final FileWriterThread writer = new FileWriterThread();
    public final AgentStore agents;
    public final SessionStore sessions;
    public final RatingStore ratings;

    public Store(Path dir) throws IOException {
        sessions = new SessionStore(dir.resolve("sessions"), writer); // tạo luôn thư mục data/
        agents = new AgentStore(dir.resolve("agents.json"));
        ratings = new RatingStore(dir.resolve("ratings.log"), writer);
    }

    /** Chờ ghi xong mọi thứ (khi tắt server). */
    public void flush() { writer.flush(); }
}
