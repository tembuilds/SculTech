package dev.scultech.visualtest;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/** Collects every WARN and ERROR line that has to do with our mod, from any thread. */
final class LogWatch extends AbstractAppender {
    private static final int MAX_LENGTH = 1500;
    private final Pattern ours;
    private final Set<String> problems = new LinkedHashSet<>();

    private LogWatch(Pattern ours) {
        super("ScultechLogWatch", null, null, true, Property.EMPTY_ARRAY);
        this.ours = ours;
    }

    static LogWatch install(Pattern ours) {
        LogWatch watch = new LogWatch(ours);
        watch.start();
        ((Logger) LogManager.getRootLogger()).addAppender(watch);
        return watch;
    }

    @Override
    public void append(LogEvent event) {
        if (!event.getLevel().isMoreSpecificThan(Level.WARN) || event.getLoggerName().startsWith("dev.scultech.visualtest")) {
            return;
        }
        // Read the text now: log4j reuses the event object.
        String text = event.getLevel() + " [" + event.getLoggerName() + "] " + event.getMessage().getFormattedMessage();
        if (event.getThrown() != null) {
            StringWriter trace = new StringWriter();
            event.getThrown().printStackTrace(new PrintWriter(trace));
            text += "\n" + trace;
        }
        if (ours.matcher(text).find()) {
            synchronized (problems) {
                problems.add(text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH) + " ..." : text);
            }
        }
    }

    List<String> problems() {
        synchronized (problems) {
            return new ArrayList<>(problems);
        }
    }
}
