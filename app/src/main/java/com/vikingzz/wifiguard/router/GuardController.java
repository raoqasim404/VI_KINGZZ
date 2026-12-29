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
        /** Literal switch fields off the router's filter page, e.g. "enableFilter=1 Mode=0". */
        public final String filterRaw;
        /** Which page answered, e.g. /html/bbsp/macfilter. */
        public final String filterPage;
        public final int filterEntries;
        public final long at;

        Status(boolean blocked, boolean online, String name, String ip, String mac,
               boolean filterEnabled, boolean whitelist, int otherBlocked,
               String filterRaw, String filterPage, int filterEntries) {
            this.blocked = blocked;
            this.online = online;
            this.name = name;
            this.ip = ip;
            this.mac = mac;
            this.filterEnabled = filterEnabled;
            this.whitelist = whitelist;
            this.otherBlocked = otherBlocked;
            this.filterRaw = filterRaw == null ? "" : filterRaw;
            this.filterPage = filterPage == null ? "" : filterPage;
            this.filterEntries = filterEntries;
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

    /** Which control pages this firmware serves - for the settings screen. */
    public void capabilities(final Bg.Callback<String> cb) {
        GuardApp.bg().run(new Runnable() {
            @Override
            public void run() {
                try {
                    HuaweiClient c = client();
                    c.ensureSession(SESSION_MAX_AGE_MS);
                    c.filter();
                    GuardApp.bg().deliver(cb, c.probePages(), null);
                } catch (Exception e) {
                    GuardApp.bg().deliver(cb, null, e);
                }
            }
        });
    }

    /** The router's own macfilter.asp, trimmed - for the settings screen. */
    public void filterPageExcerpt(final Bg.Callback<String> cb) {
        GuardApp.bg().run(new Runnable() {
            @Override
            public void run() {
                try {
                    HuaweiClient c = client();
                    c.ensureSession(SESSION_MAX_AGE_MS);
                    c.filter();
                    c.probePages();
                    GuardApp.bg().deliver(cb, c.filterPageExcerpt(), null);
                } catch (Exception e) {
                    GuardApp.bg().deliver(cb, null, e);
                }
            }
        });
    }

    // ---------------------------------------------------------------- reads

    public synchronized Status statusSync() throws RouterException {
        if (prefs.targetMac().isEmpty()) {
            throw new RouterException(RouterException.Kind.ROUTER_STATE,
                    "No device has been chosen yet");
        }
        HuaweiClient c = client();
        c.ensureSession(SESSION_MAX_AGE_MS);

        FilterState f = c.filter();
        List<RouterDevice> devices = c.devices();
        RouterDevice match = resolve(devices);
        String mac = match != null && !match.mac.isEmpty() ? match.mac : prefs.targetMac();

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
                others,
                f.raw,
                c.filterPage(),
                f.entries.size());
        prefs.setLastBlocked(s.blocked ? 1 : 0);
        log.add(TAG, "status: " + f.describe() + " target=" + mac
                + " online=" + s.online + " blocked=" + s.blocked);
        log.add(TAG, "router devices: " + summarize(devices));
        log.add(TAG, "filter list: " + describeEntries(f));
        return s;
    }

    // --------------------------------------------------------------- writes

    public synchronized Status setBlockedSync(boolean block) throws RouterException {
        if (prefs.targetMac().isEmpty()) {
            throw new RouterException(RouterException.Kind.ROUTER_STATE,
                    "No device has been chosen yet");
        }
        HuaweiClient c = client();
        c.ensureSession(SESSION_MAX_AGE_MS);

        FilterState f = c.filter();
        List<RouterDevice> devices = c.devices();
        RouterDevice match = resolve(devices);
        String mac = match != null && !match.mac.isEmpty() ? match.mac : prefs.targetMac();
        boolean wasOnline = match != null && match.online;
        log.add(TAG, (block ? "block " : "allow ") + mac + " (router name="
                + (match == null ? "not in device list" : match.name)
                + " " + (match != null && match.online ? "online" : "offline") + ")");
        log.add(TAG, "router devices: " + summarize(devices));

        if (block) {
            if (f.whitelist) {
                throw new RouterException(RouterException.Kind.ROUTER_STATE,
                        "The router is in \"allow only listed\" mode. Switch it to "
                                + "\"block listed\" in the router's own Wi-Fi settings once, then retry.");
            }
            log.add(TAG, "filter before: " + f.describe());

            // Same order the router's own page uses: put the device in the
            // table first, re-read the page (so the table blob we send back
            // already contains it), then submit the whole form with the switch
            // set. Two half-writes are what kept failing on this firmware.
            if (f.find(mac) == null) {
                c.addEntry(mac, prefs.targetName(), f.token);
                f = c.filter();
                log.add(TAG, "filter after add: " + f.describe());
                if (f.find(mac) == null) {
                    throw new RouterException(RouterException.Kind.ROUTER_STATE,
                            "The router accepted the request but the device never appeared "
                                    + "in its block list");
                }
            }

            boolean wasEnabled = f.enabled;
            boolean accepted = c.setFilterMode(true, f.token);
            f = c.filter();
            log.add(TAG, "filter after enable: " + f.describe() + " accepted=" + accepted);

            if (!f.enabled) {
                throw new RouterException(RouterException.Kind.ROUTER_STATE,
                        "The router would not switch its MAC filter on"
                                + (accepted ? " (it accepted the request but still reports OFF)."
                                : " (it refused the request).") + " Nothing was blocked.");
            }
            if (f.whitelist) {
                // Safety interlock: this firmware answered the switch by
                // going into allow-list mode, which would cut off every
                // device that is not listed. Put it straight back.
                c.setFilterMode(false, f.token);
                prefs.setWeEnabledFilter(false);
                throw new RouterException(RouterException.Kind.UNSUPPORTED,
                        "This router only offers \"allow only listed devices\" filtering, "
                                + "which would cut off other devices too. Nothing was changed.");
            }
            if (!wasEnabled) {
                prefs.setWeEnabledFilter(true);
            }
            if (f.find(mac) == null) {
                throw new RouterException(RouterException.Kind.ROUTER_STATE,
                        "The switch went on but the device fell out of the block list.");
            }

            log.add(TAG, "blocked " + mac);
            if (wasOnline) {
                boolean dropped = waitForDrop(c, mac);
                log.add(TAG, dropped
                        ? "target left the network - block is live"
                        : "target is still online 6s after the rule was written");
            }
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
                c.setFilterMode(false, f.token);
                prefs.setWeEnabledFilter(false);
                f = c.filter();
            }
            log.add(TAG, "unblocked " + mac);
        }

        return statusAfter(c, f, mac);
    }

    /**
     * Watches the router's own device list for a few seconds. A MAC filter acts
     * when a client (re)joins, so the honest signal that it worked is the target
     * disappearing from the router - not the colour of a button.
     */
    private boolean waitForDrop(HuaweiClient c, String mac) {
        for (int i = 0; i < 3; i++) {
            try {
                Thread.sleep(2000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
            try {
                RouterDevice d = find(c.devices(), mac);
                if (d == null || !d.online) {
                    return true;
                }
            } catch (RouterException e) {
                log.add(TAG, "poll: " + e.getMessage());
            }
        }
        return false;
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
                others,
                f.raw,
                c.filterPage(),
                f.entries.size());
        prefs.setLastBlocked(s.blocked ? 1 : 0);
        return s;
    }


    /**
     * The device the user means, even after Android rotates its private MAC.
     *
     * The OPPO publishes a randomised, locally-administered address on this
     * network (d2:ed:…), so the address in the router's list can change between
     * sessions - and a block written against the old address silently does
     * nothing. Exact MAC first; if that is gone, follow the device by name and
     * rewrite the stored target.
     */
    private RouterDevice resolve(List<RouterDevice> devices) {
        if (devices == null || devices.isEmpty()) {
            return null;
        }
        String stored = prefs.targetMac();
        RouterDevice exact = find(devices, stored);

        RouterDevice byName = null;
        String want = canonical(prefs.targetName());
        if (!want.isEmpty()) {
            for (RouterDevice d : devices) {
                if (canonical(d.name).equals(want) && !d.mac.isEmpty()) {
                    byName = d;
                    break;
                }
            }
        }

        // A phone that was blocked can still show up under its old address as
        // offline while it sits on the network with a freshly rotated MAC. A
        // live match always beats a dead one, whichever way it was found.
        RouterDevice pick;
        if (exact != null && exact.online) {
            pick = exact;
        } else if (byName != null && byName.online) {
            pick = byName;
        } else if (exact != null) {
            pick = exact;
        } else {
            pick = byName;
        }

        if (pick != null && !pick.mac.isEmpty() && !sameMac(pick.mac, stored)) {
            log.add(TAG, "target follows the device: " + stored + " -> " + pick.mac
                    + " (" + pick.name + (pick.online ? ", online" : ", offline") + ")");
            prefs.setTarget(pick.mac, pick.name.isEmpty() ? prefs.targetName() : pick.name, pick.ip);
        }
        return pick;
    }

    private static String canonical(String s) {
        return s == null ? "" : s.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "");
    }

    private static String summarize(List<RouterDevice> devices) {
        StringBuilder sb = new StringBuilder();
        for (RouterDevice d : devices) {
            if (sb.length() > 0) {
                sb.append(" | ");
            }
            sb.append(d.name.isEmpty() ? "?" : d.name).append(' ')
                    .append(d.mac).append(' ').append(d.ip.isEmpty() ? "-" : d.ip)
                    .append(d.online ? " online" : " offline");
            if (sb.length() > 600) {
                sb.append(" ...");
                break;
            }
        }
        return sb.length() == 0 ? "(none)" : sb.toString();
    }

    private static String describeEntries(FilterState f) {
        if (f.entries.isEmpty()) {
            return "(empty)";
        }
        StringBuilder sb = new StringBuilder();
        for (FilterState.Entry e : f.entries) {
            if (sb.length() > 0) {
                sb.append(" | ");
            }
            sb.append(e.mac);
            if (e.domain == null || e.domain.isEmpty()) {
                sb.append(" [no id]");
            }
            if (sb.length() > 400) {
                sb.append(" ...");
                break;
            }
        }
        return sb.toString();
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
