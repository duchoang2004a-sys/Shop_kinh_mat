package com.eyestore.core.logging;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Structured local logger matching Section 16.1.
 * Enforces category tags, sensitive field redaction, and 512 KB rolling file limit inside app private files.
 */
public final class Logger {
    private static final long MAX_LOG_BYTES = 512L * 1024L;
    private static File logFile;

    private Logger() {}

    public static synchronized void init(Context context) {
        if (context == null) return;
        File dir = new File(context.getFilesDir(), "eyestore_logs");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        logFile = new File(dir, "eyestore.log");
    }

    public static void i(String category, String message) {
        write("INFO", category, message, null);
    }

    public static void w(String category, String message) {
        write("WARN", category, message, null);
    }

    public static void e(String category, String message, Throwable err) {
        write("ERROR", category, message, err);
    }

    private static synchronized void write(String level, String category, String message, Throwable err) {
        String safeMsg = redactSensitive(message == null ? "" : message);
        String tag = "EYESTORE_" + category;
        if ("ERROR".equals(level)) Log.e(tag, safeMsg, err);
        else if ("WARN".equals(level)) Log.w(tag, safeMsg);
        else Log.i(tag, safeMsg);

        if (logFile == null) return;
        try {
            if (logFile.exists() && logFile.length() > MAX_LOG_BYTES) {
                File backup = new File(logFile.getParentFile(), "eyestore.log.prev");
                if (backup.exists()) //noinspection ResultOfMethodCallIgnored
                    backup.delete();
                //noinspection ResultOfMethodCallIgnored
                logFile.renameTo(backup);
            }
            String ts = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(new Date());
            try (FileWriter fw = new FileWriter(logFile, true)) {
                fw.write(ts + " [" + level + "] [" + category + "] " + safeMsg + "\n");
            }
        } catch (IOException ignored) {
        }
    }

    private static String redactSensitive(String raw) {
        return raw.replaceAll("(?i)(password|token|cvv|secret)=[^\\s,&]+", "$1=***");
    }
}
