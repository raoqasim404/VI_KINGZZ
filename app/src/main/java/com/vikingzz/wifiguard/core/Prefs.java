package com.vikingzz.wifiguard.core;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Non-secret settings live in a normal SharedPreferences file.
 * The router password lives only in {@link SecretStore}.
 */
public final class Prefs {

    private static final String FILE = "vk_prefs_v1";
    private static final String SLOT_PASSWORD = "router.password";

    private static final String K_HOST = "router.host";
    private static final String K_USER = "router.user";
    private static final String K_TARGET_MAC = "target.mac";
    private static final String K_TARGET_NAME = "target.name";
    private static final String K_TARGET_IP = "target.ip";
    private static final String K_WE_ENABLED_FILTER = "filter.enabled.by.us";
    private static final String K_REQUIRE_UNLOCK = "ui.require.unlock";
    private static final String K_SEEN_INTRO = "ui.seen.intro";
    private static final String K_LAST_BLOCKED = "state.last.blocked";
    private static final String K_WIPED = "ui.wiped";

    private final SharedPreferences sp;
    private final SecretStore secrets;

    public Prefs(Context context) {
        Context app = context.getApplicationContext();
        this.sp = app.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        this.secrets = new SecretStore(app);
        if (!sp.getBoolean(K_SEEN_INTRO, false) && !sp.getBoolean(K_WIPED, false)
                && BootDefaults.PREFILL) {
            sp.edit()
                    .putBoolean(K_SEEN_INTRO, true)
                    .putString(K_TARGET_MAC, BootDefaults.TARGET_MAC)
                    .putString(K_TARGET_NAME, BootDefaults.TARGET_NAME)
                    .putString(K_TARGET_IP, BootDefaults.TARGET_IP)
                    .apply();
        }
    }

    // ---------------------------------------------------------- router

    public String host() {
        String v = sp.getString(K_HOST, "");
        if (v != null && !v.isEmpty()) {
            return v;
        }
        return defaultsAllowed() ? BootDefaults.HOST : "";
    }

    private boolean defaultsAllowed() {
        return BootDefaults.PREFILL && !sp.getBoolean(K_WIPED, false);
    }

    public String user() {
        String v = sp.getString(K_USER, "");
        if (v != null && !v.isEmpty()) {
            return v;
        }
        return defaultsAllowed() ? BootDefaults.USER : "";
    }

    public String password() {
        String v = secrets.get(SLOT_PASSWORD);
        if (v != null && !v.isEmpty()) {
            return v;
        }
        return defaultsAllowed() ? BootDefaults.PASSWORD : "";
    }

    public void setRouter(String host, String user, String password) {
        sp.edit().putString(K_HOST, host).putString(K_USER, user).apply();
        secrets.put(SLOT_PASSWORD, password);
    }

    public boolean hasCredentials() {
        return !user().isEmpty() && !password().isEmpty() && !host().isEmpty();
    }

    // ---------------------------------------------------------- target

    public String targetMac() {
        String v = sp.getString(K_TARGET_MAC, null);
        return v == null ? "" : v;
    }

    public String targetName() {
        String v = sp.getString(K_TARGET_NAME, null);
        return v == null || v.isEmpty() ? "This device" : v;
    }

    public String targetIp() {
        String v = sp.getString(K_TARGET_IP, null);
        return v == null ? "" : v;
    }

    public boolean hasTarget() {
        return !targetMac().isEmpty();
    }

    public void setTarget(String mac, String name, String ip) {
        sp.edit()
                .putString(K_TARGET_MAC, mac)
                .putString(K_TARGET_NAME, name)
                .putString(K_TARGET_IP, ip)
                .apply();
    }

    // ---------------------------------------------------------- misc

    public boolean weEnabledFilter() {
        return sp.getBoolean(K_WE_ENABLED_FILTER, false);
    }

    public void setWeEnabledFilter(boolean v) {
        sp.edit().putBoolean(K_WE_ENABLED_FILTER, v).apply();
    }

    public boolean requireUnlock() {
        return sp.getBoolean(K_REQUIRE_UNLOCK, false);
    }

    public void setRequireUnlock(boolean v) {
        sp.edit().putBoolean(K_REQUIRE_UNLOCK, v).apply();
    }

    /** -1 unknown, 0 allowed, 1 blocked. Used for the tile label while offline. */
    public int lastBlocked() {
        return sp.getInt(K_LAST_BLOCKED, -1);
    }

    public void setLastBlocked(int v) {
        sp.edit().putInt(K_LAST_BLOCKED, v).apply();
    }

    public void forgetEverything() {
        secrets.wipe();
        sp.edit().clear().putBoolean(K_WIPED, true).apply();
    }
}
