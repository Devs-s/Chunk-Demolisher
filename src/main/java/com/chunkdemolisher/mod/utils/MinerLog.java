package com.chunkdemolisher.mod.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Centralized logging facade for the mod.
 *
 * <p>Wrapping SLF4J behind a single class means every subsystem logs with a
 * consistent prefix and we have one place to change verbosity/format if the
 * logging strategy needs to evolve (e.g. routing safety events to a separate
 * audit logger).</p>
 */
public final class MinerLog {

    private static final Logger LOGGER = LoggerFactory.getLogger("Chunk-Demolisher");

    private MinerLog() {
        // Utility class, no instances.
    }

    public static void info(String message, Object... args) {
        LOGGER.info(message, args);
    }

    public static void warn(String message, Object... args) {
        LOGGER.warn(message, args);
    }

    public static void error(String message, Object... args) {
        LOGGER.error(message, args);
    }

    public static void debug(String message, Object... args) {
        LOGGER.debug(message, args);
    }
}
