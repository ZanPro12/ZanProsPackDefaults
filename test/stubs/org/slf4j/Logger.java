package org.slf4j;

/** Test stand-in for SLF4J: prints log lines so test output shows what the mod reported. */
public class Logger {
    public void info(String message, Object... args) {
        System.out.println("    [log] " + format(message, args));
    }

    public void warn(String message, Object... args) {
        System.out.println("    [warn] " + format(message, args));
    }

    private static String format(String message, Object... args) {
        StringBuilder out = new StringBuilder(message);
        for (Object arg : args) {
            int at = out.indexOf("{}");
            if (at < 0) break;
            out.replace(at, at + 2, String.valueOf(arg));
        }
        return out.toString();
    }
}
