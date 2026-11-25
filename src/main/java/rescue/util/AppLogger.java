package rescue.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Configures application logging. Log lines go to {@code logs/rescue-system.log} (not the console, so the
 * menu stays readable) and include the thread name, which makes the concurrent processing visible in the log.
 *
 * @author RGU ID 2522837
 */
public final class AppLogger {

    private static final String ROOT_NAME = "rescue";
    private static boolean configured;

    private AppLogger() {
        // utility class
    }

    /** @return a logger for the given class, configuring file logging on first use */
    public static synchronized Logger get(Class<?> owner) {
        if (!configured) {
            configure(Paths.get("logs"));
        }
        return Logger.getLogger(owner.getName());
    }

    /**
     * Directs logging to a file inside {@code logDir}. If the file cannot be opened the application keeps
     * working (logging is not essential) and a warning is printed once to standard error.
     */
    public static synchronized void configure(Path logDir) {
        configured = true;
        Logger root = Logger.getLogger(ROOT_NAME);
        root.setUseParentHandlers(false);
        root.setLevel(Level.INFO);
        for (java.util.logging.Handler h : root.getHandlers()) {
            root.removeHandler(h);
            h.close();
        }
        try {
            Files.createDirectories(logDir);
            FileHandler handler = new FileHandler(logDir.resolve("rescue-system.log").toString(), true);
            handler.setEncoding("UTF-8");
            handler.setFormatter(new Formatter() {
                @Override
                public String format(LogRecord r) {
                    return String.format("%1$tF %1$tT.%1$tL [%2$s] %3$-7s %4$s - %5$s%n",
                            r.getMillis(), Thread.currentThread().getName(), r.getLevel(),
                            shortName(r.getLoggerName()), formatMessage(r));
                }
            });
            root.addHandler(handler);
        } catch (IOException | SecurityException e) {
            System.err.println("Warning: logging to file is disabled (" + e.getMessage() + ")");
        }
    }

    private static String shortName(String name) {
        if (name == null) {
            return "";
        }
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1) : name;
    }
}
