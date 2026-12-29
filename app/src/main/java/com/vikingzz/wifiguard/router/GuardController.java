package com.vikingzz.wifiguard.router;

import com.vikingzz.wifiguard.core.Bg;
import com.vikingzz.wifiguard.core.GuardApp;
import com.vikingzz.wifiguard.core.GuardLog;
import com.vikingzz.wifiguard.core.Prefs;

import java.util.List;
import java.util.Locale;

/**
 * The whole user-visible behaviour of the app, in three calls:
 * {@link #refresh}, {@link #setBlocked} and {@link #toggle}.
 *
 * Every mutation is verified by re-reading the router afterwards - "the router
 * said OK" is not treated as success on this hardware.
 */
public final class GuardController {

    private static final String TAG = "guard";
    private static final long SESSION_MAX_AGE_MS = 60_000L;

    /** Immutable view of everything the home screen shows. */
    public static final class Status {
        public final boolean blocked;
        public final boolean online;
        public final String name;
        public final String ip;
        public final String mac;
        public final boolean filterEnabled;
        public final boolean whitelist;
        public final int otherBlocked;
        public final long at;

        Status(boolean blocked, boolean online, String name, String ip, String mac,
               boolean filterEnabled, boolean whitelist, int otherBlocked) {
            this.blocked = blocked;
            this.online = online;
            this.name = name;
            this.ip = ip;
            this.mac = mac;
            this.filterEnabled = filterEnabled;
            this.whitelist = whitelist;
            this.otherBlocked = otherBlocked;
            this.at = System.currentTimeMillis();
        }
    }

    private final Prefs prefs;
    private final GuardLog log;
    private volatile HuaweiClient client;

    public GuardController(Prefs prefs, GuardLog log) {
        this.prefs = prefs;
        this.log = log;
    }

    // ------------------------------------------------------------- plumbing

    private HuaweiClient client() throws RouterException {
        if (client == null) {
            client = new HuaweiClient(prefs.host(), prefs.user(), prefs.password());
        }
        return client;
    }

    /**
     * Forget the cached session/client (after a credentials or target change).
     * Deliberately not synchronized: it is called from the UI thread and must
     * never wait behind an in-flight router operation. Losing the race just
     * means an already-running request finishes with the previous client.
     */
    public void reset() {
        client = null;
    }

    public void refresh(final Bg.Callback<Status> cb) {
        GuardApp.bg().run(new Runnable() {
            @Override
            public void run() {
                try {
                    GuardApp.bg().deliver(cb, statusSync(), null);
                } catch (Exception e) {
                    GuardApp.bg().deliver(cb, null, e);
                }
            }
        });
    }

    /** Log in (if needed) and list every device the router knows about. */
    public void devices(final Bg.Callback<List<RouterDevice>> cb) {
        GuardApp.bg().run(new Runnable() {
            @Override
            public void run() {
                try {
                    GuardApp.bg().deliver(cb, devicesSync(), null);
                } catch (Exception e) {
                    GuardApp.bg().deliver(cb, null, e);
                }
            }
        });
    }

    public synchronized List<RouterDevice> devicesSync() throws RouterException {
        HuaweiClient c = client();
        c.ensureSession(SESSION_MAX_AGE_MS);
        return c.devices();
    }

    /**
     * Sign in with credentials that are not saved yet (setup screen), so a typo
     * never overwrites a working configuration.
     */
    public void validate(final String host, final String user, final String pass,
                         final Bg.Callback<List<RouterDevice>> cb) {
        GuardApp.bg().run(new Runnable() {
            @Override
            public void run() {
                try {
                    HuaweiClient probe = new HuaweiClient(host, user, pass);
                    probe.login();
                    List<RouterDevice> devices = probe.devices();
                    GuardApp.bg().deliver(cb, devices, null);
                } catch (Exception e) {
                    GuardApp.bg().deliver(cb, null, e);
                }
            }
        });
    }

    public void setBlocked(final boolean blocked, final Bg.Callback<Status> cb) {
        GuardApp.bg().run(new Runnable() {
            @Override
            public void run() {
                try {
                    GuardApp.bg().deliver(cb, setBlockedSync(blocked), null);
                } catch (Exception e) {
                    GuardApp.bg().deliver(cb, null, e);
                }
            }
        });
    }

    /** Flips whatever the router currently reports. Used by the Quick Settings tile. */
    public void toggle(final Bg.Callback<Status> cb) {
        GuardApp.bg().run(new Runnable() {
            @Override
            public void run() {
                try {
                    Status now = statusSync();
                    GuardApp.bg().deliver(cb, setBlockedSync(!now.blocked), null);
                } catch (Exception e) {
                    GuardApp.bg().deliver(cb, null, e);
                }
            }
        });
    }

    // ---------------------------------------------------------------- reads

    public synchronized Status statusSync() throws RouterException {
        String mac = prefs.targetMac();
        if (mac.isEmpty()) {
            throw new RouterException(RouterException.Kind.ROUTER_STATE,
                    "No device has been chosen yet");
        }
        HuaweiClient c = client();
        c.ensureSession(SESSION_MAX_AGE_MS);

        FilterState f = c.filter();
        List<RouterDevice> devices = c.devices();
        RouterDevice match = find(devices, mac);

        if (match != null) {
            prefs.setTarget(mac,
                    match.name.isEmpty() ? prefs.targetName() : match.name,
                    match.ip.isEmpty() ? prefs.targetIp() : match.ip);
        }

        int others = 0;
        for (FilterState.Entry e : f.entries) {
            if (!sameMac(e.mac, mac)) {
                others++;
            }
        }

        Status s = new Status(
                f.isBlocked(mac),
                match != null && match.online,
                prefs.targetName(),
                match != null && !match.ip.isEmpty() ? match.ip : prefs.targetIp(),
                mac,
                f.enabled,
                f.whitelist,
                others);
        prefs.setLastBlocked(s.blocked ? 1 : 0);
        log.add(TAG, "status: " + f.describe() + " online=" + s.online + " blocked=" + s.blocked);
        return s;
    }

    // --------------------------------------------------------------- writes

    public synchronized Status setBlockedSync(boolean block) throws RouterException {
        String mac = prefs.targetMac();
        if (mac.isEmpty()) {
            throw new RouterException(RouterException.Kind.ROUTER_STATE,
                    "No device has been chosen yet");
        }
        HuaweiClient c = client();
        c.ensureSession(SESSION_MAX_AGE_MS);

        FilterState f = c.filter();

        if (block) {
            if (!f.enabled) {
                c.setFilterMode(true, false, f.token);
                prefs.setWeEnabledFilter(true);
                f = c.filter();
                if (!f.enabled) {
                    throw new RouterException(RouterException.Kind.ROUTER_STATE,
                            "The router did not switch MAC filtering on");
                }
                if (f.whitelist) {
                    // Safety interlock: this firmware answered the switch by
                    // going into allow-list mode, which would cut off every
                    // device that is not listed. Put it straight back.
                    c.setFilterMode(false, false, f.token);
                    prefs.setWeEnabledFilter(false);
                    throw new RouterException(RouterException.Kind.UNSUPPORTED,
                            "This router only offers \"allow only listed devices\" filtering, "
                                    + "which would cut off other devices too. Nothing was changed.");
                }
            } else if (f.whitelist) {
                throw new RouterException(RouterException.Kind.ROUTER_STATE,
                        "The router is in \"allow only listed\" mode. Switch it to "
                                + "\"block listed\" in the router's own Wi-Fi settings once, then retry.");
            }
            if (f.find(mac) == null) {
                c.addEntry(mac, prefs.targetName(), f.token);
                f = c.filter();
                if (f.find(mac) == null) {
                    throw new RouterException(RouterException.Kind.ROUTER_STATE,
                            "The router accepted the request but the device never appeared "
                                    + "in its block list");
                }
            }
            log.add(TAG, "blocked " + mac);
        } else {
            if (f.enabled && !f.whitelist) {
                FilterState.Entry entry = f.find(mac);
                if (entry != null) {
                    c.removeEntry(entry.domain, f.token);
                    f = c.filter();
                    if (f.find(mac) != null) {
                        throw new RouterException(RouterException.Kind.ROUTER_STATE,
                                "The router did not remove the block");
                    }
                }
            } else if (f.enabled) {
                // whitelist mode: being absent from the list is what blocks it
                if (f.find(mac) == null) {
                    c.addEntry(mac, prefs.targetName(), f.token);
                    f = c.filter();
                }
            }
            // leave the router as we found it: if we were the ones who enabled
            // the filter and nothing is blocked any more, switch it back off.
            if (prefs.weEnabledFilter() && f.enabled && f.entries.isEmpty()) {
                c.setFilterMode(false, false, f.token);
                prefs.setWeEnabledFilter(false);
                f = c.filter();
            }
            log.add(TAG, "unblocked " + mac);
        }

        return statusAfter(c, f, mac);
    }

    private Status statusAfter(HuaweiClient c, FilterState f, String mac) throws RouterException {
        RouterDevice match = find(c.devices(), mac);
        int others = 0;
        for (FilterState.Entry e : f.entries) {
            if (!sameMac(e.mac, mac)) {
                others++;
            }
        }
        Status s = new Status(
                f.isBlocked(mac),
                match != null && match.online,
                prefs.targetName(),
                match != null && !match.ip.isEmpty() ? match.ip : prefs.targetIp(),
                mac,
                f.enabled,
                f.whitelist,
                others);
        prefs.setLastBlocked(s.blocked ? 1 : 0);
        return s;
    }

    // -------------------------------------------------------------- helpers

    public static RouterDevice find(List<RouterDevice> devices, String mac) {
        if (devices == null || mac == null) {
            return null;
        }
        for (RouterDevice d : devices) {
            if (sameMac(d.mac, mac)) {
                return d;
            }
        }
        return null;
    }

    public static boolean sameMac(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return normalizeMac(a).equals(normalizeMac(b));
    }

    public static String normalizeMac(String mac) {
        return mac == null ? "" : mac.trim().replace('-', ':').toLowerCase(Locale.US);
    }
}
