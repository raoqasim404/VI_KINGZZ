package com.vikingzz.wifiguard.core;

import android.text.TextUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * In-memory diagnostics ring buffer. Never persists, never leaves the device.
 * Secrets are stripped before anything is stored (see {@link #redact(String)}).
 */
public final class GuardLog {

    public interface Listener {
        void onLogChanged();
    }

    private static final int CAPACITY = 250;
    private static final ArrayDeque<String> LINES = new ArrayDeque<String>();
    private static final List<Listener> LISTENERS = new ArrayList<Listener>();
    private static final SimpleDateFormat TS =
            new SimpleDateFormat("HH:mm:ss", Locale.US);

    /** Last-resort logging from code without a GuardApp (e.g. static init). */
    static void staticLog(String msg) {
        synchronized (LINES) {
            LINES.addLast(TS.format(new Date()) + "  sys  " + redact(msg));
            while (LINES.size() > CAPACITY) {
                LINES.removeFirst();
            }
        }
    }

    public synchronized void add(String tag, String msg) {
        String line = TS.format(new Date()) + "  " + tag + "  " + redact(msg);
        LINES.addLast(line);
        while (LINES.size() > CAPACITY) {
            LINES.removeFirst();
        }
        if (!LISTENERS.isEmpty()) {
            List<Listener> copy = new ArrayList<Listener>(LISTENERS);
            for (Listener l : copy) {
                l.onLogChanged();
            }
        }
    }

    public static void i(String tag, String msg) {
        if (GuardApp.get() != null) {
            GuardApp.log().add(tag, msg);
        }
    }

    public synchronized String dump() {
        StringBuilder sb = new StringBuilder();
        for (String l : LINES) {
            sb.append(l).append('\n');
        }
        return sb.toString();
    }

    public synchronized List<String> lines() {
        return new ArrayList<String>(LINES);
    }

    public synchronized void clear() {
        LINES.clear();
    }

    public synchronized void addListener(Listener l) {
        LISTENERS.add(l);
    }

    public synchronized void removeListener(Listener l) {
        LISTENERS.remove(l);
    }

    /**
     * Removes anything that looks like a credential or a one-time router token
     * before a line ever reaches the buffer.
     */
    public static String redact(String s) {
        if (s == null) {
            return "";
        }
        String out = s;
        out = out.replaceAll("(?i)(PassWord=)[^&\\s]*", "$1<redacted>");
        out = out.replaceAll("(?i)(x\\.X_HW_Token=)[^&\\s]*", "$1<token>");
        out = out.replaceAll("(?i)(hwonttoken\"?\\s+value=\"?)[0-9a-fA-F]{8,}", "$1<token>");
        out = out.replaceAll("(?i)(password\\s*[:=]\\s*)\\S+", "$1<redacted>");
        return out;
    }

    public static boolean isBlank(String s) {
        return TextUtils.isEmpty(s) || s.trim().isEmpty();
    }
}
