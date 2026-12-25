package utils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Đọc và ghi file JSON. */
public final class JsonFile {
    private JsonFile() {}

    public static Object read(Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        String json = new String(bytes, StandardCharsets.UTF_8);
        return Json.parse(json);
    }

    /** Ghi ra file tạm rồi đổi tên, để mất điện giữa chừng cũng không hỏng file cũ. */
    public static void write(Path file, String json) {
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.write(temp, json.getBytes(StandardCharsets.UTF_8));
            replace(temp, file);
        } catch (IOException e) {
            Log.error("Không ghi được " + file.getFileName() + ": " + e.getMessage());
        }
    }

    private static void replace(Path temp, Path file) throws IOException {
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
