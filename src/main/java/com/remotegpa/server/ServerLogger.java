package com.remotegpa.server;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Thread-safe real-time logger for TCP Server connections, requests, warnings, and errors.
 */
public final class ServerLogger {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final Object LOCK = new Object();
    private static final String LOG_FILE = "server.log";

    private ServerLogger() {
    }

    public static void info(String message) {
        log("INFO", message);
    }

    public static void warn(String message) {
        log("WARN", message);
    }

    public static void error(String message, Throwable t) {
        String detail = (t != null) ? message + " | " + t.getClass().getSimpleName() + ": " + t.getMessage() : message;
        log("ERROR", detail);
    }

    public static void error(String message) {
        log("ERROR", message);
    }

    private static void log(String level, String message) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String threadName = Thread.currentThread().getName();
        String line = String.format("[%s] [%-5s] [%s] %s", timestamp, level, threadName, message);

        synchronized (LOCK) {
            if ("ERROR".equals(level) || "WARN".equals(level)) {
                System.err.println(line);
            } else {
                System.out.println(line);
            }
            try (PrintWriter pw = new PrintWriter(new FileWriter(LOG_FILE, StandardCharsets.UTF_8, true))) {
                pw.println(line);
            } catch (IOException ignored) {
                // Avoid crashing server if log file is unwritable
            }
        }
    }
}
