package kyu.campusgrade.lecturer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

public final class FailureLog {
    private FailureLog() {}

    public static synchronized void append(String event) {
        Path log = Path.of(System.getenv().getOrDefault("KYU_LOG_FILE", "logs/failures.log"));
        try {
            Path parent = log.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(log, Instant.now() + " " + event + System.lineSeparator(),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            System.err.printf("%s FAILURE_LOG_WRITE_ERROR path=%s reason=%s%n",
                    Instant.now(), log, exception.getMessage());
        }
    }
}
