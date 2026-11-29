package com.unstableorbitals.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

/** SLF4J console logging plus the optional logs/unstable_orbitals.log strike journal. */
public final class Log {
    public static final String MOD_ID = "unstable_orbitals";
    private static final Logger LOGGER = LoggerFactory.getLogger("UnstableOrbitals");
    private static final Path LOG_FILE = Path.of("logs", "unstable_orbitals.log");
    private static volatile boolean fileEnabled = true;
    private static boolean fileErrorReported = false;

    private Log() {}

    public static void setFileEnabled(boolean enabled) {
        fileEnabled = enabled;
    }

    public static void info(String message, Object... args) {
        LOGGER.info(message, args);
    }

    public static void warn(String message, Object... args) {
        LOGGER.warn(message, args);
    }

    public static void error(String message, Throwable t) {
        LOGGER.error(message, t);
    }

    /** One line per strike: timestamp, player name + UUID, rod type, settings, dimension, target. */
    public static void strike(String playerName, String playerUuid, String rodType, String settings,
                              String dimension, double x, double y, double z) {
        String line = String.format("%s player=%s uuid=%s rod=%s settings={%s} dimension=%s target=%.1f,%.1f,%.1f",
                OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                playerName, playerUuid, rodType, settings, dimension, x, y, z);
        LOGGER.info("[strike] {}", line);
        if (!fileEnabled) {
            return;
        }
        try {
            Path parent = LOG_FILE.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(LOG_FILE, line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException | RuntimeException e) {
            if (!fileErrorReported) {
                fileErrorReported = true;
                LOGGER.warn("Could not write {}: {}", LOG_FILE, e.toString());
            }
        }
    }
}
