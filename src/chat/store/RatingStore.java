package chat.store;

import chat.util.Log;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Lưu đánh giá vào data/ratings.log, mỗi dòng một đánh giá (JSON). */
public final class RatingStore {
    private final Path file;
    private final FileWriterThread writer;

    RatingStore(Path file, FileWriterThread writer) {
        this.file = file;
        this.writer = writer;
    }

    public void append(String jsonLine) {
        writer.execute(() -> {
            try {
                Files.write(file, (jsonLine + "\n").getBytes(StandardCharsets.UTF_8),
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                Log.error("Không ghi được đánh giá: " + e.getMessage());
            }
        });
    }
}
