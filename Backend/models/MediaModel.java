package models;

import entities.MediaFile;
import utils.Json;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ảnh, video gửi trong chat.
 * Thông tin file (thuộc phiên nào, loại gì, nặng bao nhiêu) nằm ở bảng media trong db.json.
 * Nội dung file nằm riêng trong thư mục uploads/, tên file chính là mã ngẫu nhiên nên không đoán được,
 * và không lấy tên do người dùng đặt nên không thể chèn "../" để ghi ra ngoài thư mục.
 */
public final class MediaModel {
    private static final int CHUNK = 64 * 1024;

    /** mã file -> thông tin file */
    private static final Map<String, MediaFile> media = new LinkedHashMap<>();
    private static Path folder;

    private MediaModel() {}

    public static MediaFile findById(String id) {
        return media.get(id);
    }

    /** Đường dẫn file thật trên đĩa. */
    public static Path fileOf(String id) {
        return folder.resolve(id);
    }

    /**
     * Chép phần thân yêu cầu HTTP vào một file tạm trong uploads/.
     * Đọc từng khúc 64 KB, không bao giờ giữ cả file trong RAM.
     * Trả về null nếu client gửi thiếu byte (mất mạng giữa chừng); file tạm khi đó đã bị xóa.
     */
    public static Path receive(InputStream body, long size) throws IOException {
        Path temp = Files.createTempFile(folder, "dang-tai-", ".tmp");
        long received = 0;
        byte[] buffer = new byte[CHUNK];
        try (OutputStream fileOut = Files.newOutputStream(temp)) {
            int count = body.read(buffer);
            while (count > 0) {
                fileOut.write(buffer, 0, count);
                received = received + count;
                count = body.read(buffer);
            }
        } catch (IOException e) {
            discard(temp);
            return null;
        }
        if (received != size) {
            discard(temp);
            return null;
        }
        return temp;
    }

    /** Vài byte đầu của file, để service xem nội dung thật là ảnh hay video gì. */
    public static byte[] readHead(Path file, int count) throws IOException {
        byte[] head = new byte[count];
        int filled = 0;
        try (InputStream fileIn = Files.newInputStream(file)) {
            while (filled < count) {
                int read = fileIn.read(head, filled, count - filled);
                if (read < 0) {
                    break; // file ngắn hơn count byte
                }
                filled = filled + read;
            }
        }
        byte[] result = new byte[filled];
        System.arraycopy(head, 0, result, 0, filled);
        return result;
    }

    /** File tạm đã hợp lệ: đổi tên thành mã chính thức rồi ghi thông tin vào bảng. */
    public static void keep(Path temp, MediaFile file) throws IOException {
        Files.move(temp, folder.resolve(file.id), StandardCopyOption.ATOMIC_MOVE);
        media.put(file.id, file);
        Database.save();
    }

    /** Xóa hẳn một file đã lưu (ảnh đại diện cũ khi đổi ảnh mới), cả thông tin lẫn nội dung. */
    public static void remove(String id) {
        media.remove(id);
        discard(folder.resolve(id));
        Database.save();
    }

    /** Bỏ file tạm (sai loại, thiếu byte, phiên đã đóng...). */
    public static void discard(Path temp) {
        try {
            Files.deleteIfExists(temp);
        } catch (IOException e) {
            // không xóa được thì lần sau dọn tay, không ảnh hưởng ai
        }
    }

    /** dataDir là thư mục dữ liệu; file nằm trong dataDir/uploads. Bảng chưa có (db.json bản cũ) thì là null. */
    static void load(Object rows, Path dataDir) throws IOException {
        folder = dataDir.resolve("uploads");
        Files.createDirectories(folder);
        media.clear();
        if (rows == null) {
            return;
        }
        for (Object row : (List<?>) rows) {
            MediaFile file = fromJson(Json.asObject(row));
            media.put(file.id, file);
        }
    }

    static List<Object> toJson() {
        List<Object> rows = new ArrayList<>();
        for (MediaFile file : media.values()) {
            rows.add(toJson(file));
        }
        return rows;
    }

    private static Map<String, Object> toJson(MediaFile file) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", file.id);
        row.put("sessionId", file.sessionId);
        row.put("owner", file.owner);
        row.put("kind", file.kind);
        row.put("mime", file.mime);
        row.put("size", file.size);
        row.put("uploader", file.uploader);
        row.put("createdAt", file.createdAt);
        return row;
    }

    private static MediaFile fromJson(Map<String, Object> row) {
        MediaFile file = new MediaFile();
        file.id = Json.str(row, "id");
        file.sessionId = Json.str(row, "sessionId");
        file.owner = Json.str(row, "owner");
        file.kind = Json.str(row, "kind");
        file.mime = Json.str(row, "mime");
        file.size = Json.num(row, "size", 0);
        file.uploader = Json.str(row, "uploader");
        file.createdAt = Json.num(row, "createdAt", 0);
        return file;
    }
}
