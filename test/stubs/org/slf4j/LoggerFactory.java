package org.slf4j;

/** Test stand-in for SLF4J's LoggerFactory. */
public final class LoggerFactory {
    public static Logger getLogger(String name) {
        return new Logger();
    }
}
