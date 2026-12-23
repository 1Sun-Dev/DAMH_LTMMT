package models;

import utils.JsonFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** "Database" của đồ án: dữ liệu nằm trong RAM, mỗi lần đổi thì ghi xuống file JSON. */
public final class Database {
    /**
     * Ổ khóa chung. Mỗi kết nối chạy trên một luồng riêng, nên hai khách có thể cùng giành một chỗ trống.
     * Router giữ khóa này trong lúc xử lý, nhờ vậy mỗi lúc chỉ một yêu cầu được sửa dữ liệu.
     */
    public static final Object LOCK = new Object();

    private Database() {}

    public static void open(Path dir) throws IOException {
        Files.createDirectories(dir);
        JsonFile.start();

        DepartmentModel.load(dir);
        AgentModel.load(dir);
        CustomerModel.load(dir);
        SessionModel.load(dir);
        NoteModel.load(dir);
        RatingModel.load(dir);
        QueueModel.clear();
    }

    public static void close() {
        JsonFile.stop();
    }
}
