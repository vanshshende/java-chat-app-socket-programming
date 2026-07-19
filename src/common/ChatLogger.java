package common;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Thread-safe, append-only chat history logger.
 *
 * Every server instance writes to a fresh dated file, e.g.
 * logs/chat_log_2026-07-15.txt, so history from different days never mixes.
 * A single shared lock keeps writes safe when many ClientHandler threads
 * log at the same time.
 */
public final class ChatLogger {

    private static final String LOG_DIR = "logs";
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Object LOCK = new Object();

    private ChatLogger() {
        // utility class, no instances
    }

    /** Appends one line to today's log file. Safe to call from any thread. */
    public static void log(String line) {
        synchronized (LOCK) {
            try {
                Files.createDirectories(Paths.get(LOG_DIR));
                String fileName = LOG_DIR + "/chat_log_" + LocalDate.now() + ".txt";
                try (PrintWriter writer = new PrintWriter(new FileWriter(fileName, true))) {
                    writer.println("[" + LocalDateTime.now().format(TS_FORMAT) + "] " + line);
                }
            } catch (IOException e) {
                // Logging must never crash the server; just report to stderr.
                System.err.println("ChatLogger: failed to write log entry - " + e.getMessage());
            }
        }
    }
}
