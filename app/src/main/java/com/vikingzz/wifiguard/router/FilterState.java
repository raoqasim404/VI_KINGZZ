package com.vikingzz.wifiguard.router;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Parsed state of the router's MAC-filter page. */
public final class FilterState {

    public static final class Entry {
        public final String domain;
        public final String mac;
        public final String alias;

        public Entry(String domain, String mac, String alias) {
            this.domain = domain;
            this.mac = mac;
            this.alias = alias;
        }
    }

    public final boolean enabled;
    public final boolean whitelist;
    public final List<Entry> entries;
    public final String token;
    /** The literal switch fields found on the page, e.g. "enableFilter=0 Mode=0". */
    public final String raw;

    public FilterState(boolean enabled, boolean whitelist, List<Entry> entries, String token) {
        this(enabled, whitelist, entries, token, "");
    }

    public FilterState(boolean enabled, boolean whitelist, List<Entry> entries, String token,
                       String raw) {
        this.enabled = enabled;
        this.whitelist = whitelist;
        this.entries = entries == null ? new ArrayList<Entry>() : entries;
        this.token = token == null ? "" : token;
        this.raw = raw == null ? "" : raw;
    }

    public Entry find(String mac) {
        if (mac == null) {
            return null;
        }
        String want = mac.trim().toLowerCase(Locale.US);
        for (Entry e : entries) {
            if (e.mac != null && e.mac.trim().toLowerCase(Locale.US).equals(want)) {
                return e;
            }
        }
        return null;
    }

    /** True when {@code mac} is currently filtered out (blacklist hit or whitelist miss). */
    public boolean isBlocked(String mac) {
        if (!enabled) {
            return false;
        }
        boolean listed = find(mac) != null;
        return whitelist ? !listed : listed;
    }

    public String describe() {
        return "filter=" + (enabled ? "on" : "off")
                + " mode=" + (whitelist ? "whitelist" : "blacklist")
                + " entries=" + entries.size()
                + (raw.isEmpty() ? "" : " (" + raw + ")");
    }
}
