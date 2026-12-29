package com.vikingzz.wifiguard.router;

import com.vikingzz.wifiguard.core.GuardLog;
import com.vikingzz.wifiguard.core.LanGuard;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Client for the Huawei HG-series / EchoLife ONT web UI (the interface served at
 * http://192.168.18.1 by the ISP-provisioned routers).
 *
 * The flow reproduced here is the one the router's own JavaScript performs:
 *
 *   POST /asp/GetRandCount.asp        -> one-time "x.X_HW_Token" (BOM prefixed)
 *   POST /login.cgi                   -> UserName / base64(PassWord) / Language / token
 *   POST /html/bbsp/userdevinfo/getuserdevinfo.asp
 *                                     -> JS literals describing every LAN client
 *   GET  /html/bbsp/macfilter/macfilter.asp
 *                                     -> filter on/off, blacklist/whitelist, entries, token
 *   POST .../set.cgi | add.cgi | del.cgi
 *                                     -> mutate the filter (each POST consumes a token)
 *
 * Known firmware quirks handled here:
 *   - the token body starts with a UTF-8 BOM,
 *   - the session is bound to the client IP, cookies are usually absent,
 *   - the ONT only tolerates spaced-out requests, and holds a single session,
 *   - the page embeds state as \xHH-escaped JS strings, not JSON,
 *   - the CGI query string must keep literal '/' in RequestFile.
 */
public final class HuaweiClient {

    private static final String TAG = "router";
    private static final String UA =
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Mobile Safari/537.36";

    /** The ONT gets flaky when hammered; keep a gap between requests. */
    private static final long MIN_GAP_MS = 900L;

    /** Page + CGI directory candidates, most likely first. */
    private static final String[] FILTER_DIRS = {
            "/html/bbsp/macfilter",
            "/html/ssmp/macfilter",
            "/html/bbsp/wlanfilter",
            "/html/bbsp/wlanfilter1"
    };

    private static final String MAC_FILTER_DOMAIN = "InternetGatewayDevice.X_HW_Security.MacFilter";

    // ---- regexes (tolerant of firmware differences) -----------------------



    private final String host;
    private final String base;
    private final String user;
    private final String password;

    private String cookieHeader = "";
    private long lastRequestAt;
    private long loginAt;
    private String filterDir;
    private String lastFilterPageBody = "";
    private boolean loggedFilterForm;
    private String formAction = "";
    private final java.util.List<String[]> formFields = new java.util.ArrayList<String[]>();

    public HuaweiClient(String host, String user, String password) throws RouterException {
        String h = LanGuard.normalizeHost(host);
        LanGuard.assertLanTarget(h);
        this.host = h;
        this.base = "http://" + h;
        this.user = user == null ? "" : user.trim();
        this.password = password == null ? "" : password;
    }

    public String host() {
        return host;
    }

    /** Pages that could hold a control that acts on a connected client. */
    private static final String[] PROBE_PAGES = {
            "/html/bbsp/wlanfilter/wlanfilter.asp",
            "/html/bbsp/wlanbasic/wlanbasic.asp",
            "/html/bbsp/macfilter/macfilter.asp",
            "/html/bbsp/accessdev/accessdev.asp",
            "/html/bbsp/parentctrl/parentctrl.asp",
            "/html/bbsp/wlandev/wlandev.asp",
            "/html/bbsp/userdevinfo/userdevinfo1.asp",
            "/html/bbsp/parentctrl/parentctrl1.asp",
            "/html/bbsp/timeRestriction/timerestriction.asp",
            "/html/bbsp/ipfilter/ipfilter.asp",
            "/html/bbsp/firewall/firewall.asp",
            "/html/bbsp/wlanmacfilter/wlanmacfilter.asp",
    };

    /** GET-only reconnaissance: which of these does this firmware actually serve? */
    public synchronized String probePages() {
        StringBuilder report = new StringBuilder();
        for (String page : PROBE_PAGES) {
            String line;
            try {
                Response r = request("GET", page, null);
                line = page + "  " + r.code + "  " + r.body.length() + "b"
                        + (r.code == 200 ? "  " + hint(r.body) : "");
            } catch (RouterException e) {
                line = page + "  " + e.getMessage();
            }
            GuardLog.i(TAG, "probe " + line);
            report.append(line).append('\n');
        }
        return report.toString();
    }

    /** First table constructor or heading on a page, to identify what it offers. */
    private static String hint(String body) {
        if (body == null || body.isEmpty()) {
            return "";
        }
        java.util.regex.Matcher ctor = java.util.regex.Pattern
                .compile("(?i)\\b(st[A-Z][A-Za-z0-9_]*)\\s*\\(").matcher(body);
        if (ctor.find()) {
            return ctor.group(1) + "(…)";
        }
        java.util.regex.Matcher title = java.util.regex.Pattern
                .compile("(?is)<title>\\s*([^<]{1,40})").matcher(body);
        return title.find() ? title.group(1).trim() : "";
    }

    /** The last macfilter.asp body, trimmed to the parts that matter. */
    public String filterPageExcerpt() {
        String body = lastFilterPageBody == null ? "" : lastFilterPageBody;
        if (body.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        String[] lines = body.split("\n");
        for (String line : lines) {
            String l = line.trim();
            if (l.isEmpty()) {
                continue;
            }
            boolean interesting = l.contains("cgi") || l.contains("name=") || l.contains("id=")
                    || l.contains("x.") || l.contains("function") || l.contains("EnableMacFilter")
                    || l.contains("MacfilterConfigList") || l.contains("stMacFilter");
            if (interesting) {
                sb.append(l.length() > 260 ? l.substring(0, 260) + " …" : l).append('\n');
            }
            if (sb.length() > 3000) {
                sb.append("… trimmed");
                break;
            }
        }
        String out = sb.length() == 0 ? body.substring(0, Math.min(1200, body.length())) : sb.toString();
        // never put a session token on a screen someone may share
        return out.replaceAll("(?i)\\b[0-9a-f]{16,}\\b", "<token>");
    }

    /** The filter page this router actually serves, e.g. /html/bbsp/macfilter. */
    public String filterPage() {
        String dir = filterDir == null ? FILTER_DIRS[0] : filterDir;
        return dir + "/macfilter.asp";
    }

    // ------------------------------------------------------------------ auth

    public synchronized void ensureSession(long maxAgeMs) throws RouterException {
        if (loginAt > 0 && System.currentTimeMillis() - loginAt < maxAgeMs) {
            return;
        }
        login();
    }

    public synchronized void login() throws RouterException {
        long started = System.currentTimeMillis();
        loginAt = 0;
        try {
            get("/");
        } catch (RouterException ignored) {
            // some firmwares 404 "/" but still serve /login.cgi; keep going
            GuardLog.i(TAG, "GET / did not answer, continuing to token step");
        }

        String raw = post("/asp/GetRandCount.asp", "");
        String token = raw.replace("\uFEFF", "").trim();
        if (token.isEmpty()) {
            throw new RouterException(RouterException.Kind.PARSING,
                    "Router did not return a login token");
        }

        String body = "UserName=" + enc(user)
                + "&PassWord=" + enc(base64(password))
                + "&Language=english"
                + "&x.X_HW_Token=" + enc(token);

        String resp = post("/login.cgi", body);

        boolean wrongCreds = resp.contains("txt_Username") || resp.contains("txt_Password");
        boolean expiredMarker = resp.contains("pageName = \"/\"") || resp.contains("pageName='/'");
        if (wrongCreds || expiredMarker) {
            throw new RouterException(RouterException.Kind.AUTH,
                    "The router rejected that username or password");
        }
        loginAt = System.currentTimeMillis();
        GuardLog.i(TAG, "logged in as " + user + " in " + (loginAt - started) + " ms");
    }

    /** Drops the cached session so the next call logs in again. */
    public synchronized void invalidateSession() {
        loginAt = 0;
    }

    // --------------------------------------------------------------- devices

    public synchronized List<RouterDevice> devices() throws RouterException {
        String ajax = post("/html/bbsp/userdevinfo/getuserdevinfo.asp", "");
        List<RouterDevice> list = PageParser.parseDevices(ajax);
        if (!list.isEmpty()) {
            return list;
        }

        String page = "";
        try {
            page = get("/html/bbsp/userdevinfo/userdevinfo1.asp");
        } catch (RouterException e) {
            GuardLog.i(TAG, "device page unavailable: " + e.getMessage());
        }
        list = PageParser.parseDevices(page);
        if (!list.isEmpty()) {
            return list;
        }

        String token = PageParser.findToken(page);
        if (!token.isEmpty()) {
            list = PageParser.parseDevices(post("/html/bbsp/userdevinfo/getuserdevinfo.asp",
                    "x.X_HW_Token=" + enc(token)));
        }
        GuardLog.i(TAG, "device list: " + list.size() + " entries");
        return list;
    }

    // ---------------------------------------------------------- mac filtering

    public synchronized FilterState filter() throws RouterException {
        RouterException last = null;
        List<String> dirs = new ArrayList<String>();
        if (filterDir != null) {
            dirs.add(filterDir);
        }
        for (String d : FILTER_DIRS) {
            if (!dirs.contains(d)) {
                dirs.add(d);
            }
        }
        for (String dir : dirs) {
            try {
                String body = get(dir + "/macfilter.asp");
                FilterState st = PageParser.parseFilter(body);
                if (!st.token.isEmpty()) {
                    filterDir = dir;
                    lastFilterPageBody = body;
                    parseFilterForm(body);
                    GuardLog.i(TAG, "filter page " + dir + " -> " + st.describe());
                    if (!loggedFilterForm) {
                        loggedFilterForm = true;
                        GuardLog.i(TAG, "filter form fields: " + formSummary(body));
                    }
                    return st;
                }
                GuardLog.i(TAG, "filter page " + dir + " -> no token");
                last = new RouterException(RouterException.Kind.PARSING,
                        "Found the MAC filter page but not its security token");
            } catch (RouterException e) {
                GuardLog.i(TAG, "filter page " + dir + " -> " + e.getMessage());
                last = e;
            }
        }
        throw last != null ? last
                : new RouterException(RouterException.Kind.UNSUPPORTED,
                "This router does not expose MAC filtering");
    }

    /** Pulls the page's own submit target and fields out of the HTML. */
    private void parseFilterForm(String body) {
        formAction = "";
        formFields.clear();
        if (body == null) {
            return;
        }
        java.util.regex.Matcher input = java.util.regex.Pattern
                .compile("(?is)<input\\b[^>]*>").matcher(body);
        while (input.find()) {
            String tag = input.group();
            String name = attr(tag, "name");
            if (name.isEmpty()) {
                name = attr(tag, "id");
            }
            if (name.isEmpty() || name.toLowerCase(java.util.Locale.US).contains("btn")) {
                continue;
            }
            formFields.add(new String[]{name, attr(tag, "value")});
        }

        // the page's own CGI link, preferring the one that belongs to this page
        java.util.regex.Matcher cgi = java.util.regex.Pattern
                .compile("(?i)[\"']([^\"'\\s]*\\.cgi\\?[^\"'\\s]*)[\"']").matcher(body);
        String fallback = "";
        while (cgi.find()) {
            String url = cgi.group(1).replace("&amp;", "&");
            if (!url.startsWith("/")) {
                String dir = filterDir == null ? FILTER_DIRS[0] : filterDir;
                url = dir + "/" + url;
            }
            if (url.toLowerCase(java.util.Locale.US).contains("macfilter")
                    && url.toLowerCase(java.util.Locale.US).contains("set.cgi")) {
                formAction = url;
                break;
            }
            if (fallback.isEmpty() && url.toLowerCase(java.util.Locale.US).contains("set.cgi")) {
                fallback = url;
            }
        }
        if (formAction.isEmpty()) {
            formAction = fallback;
        }
        GuardLog.i(TAG, "form action: " + (formAction.isEmpty() ? "(none found)" : formAction)
                + " fields=" + formFields.size());
    }

    private static String attr(String tag, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?i)" + key + "\\s*=\\s*[\"']([^\"']*)[\"']").matcher(tag);
        return m.find() ? m.group(1) : "";
    }

    private static boolean isTableField(String name) {
        String n = name.toLowerCase(java.util.Locale.US);
        return n.contains("list") || n.contains("cfg") || n.contains("table")
                || n.contains("filterinfo") || n.contains("configinfo");
    }

    /**
     * Flips the master switch.
     *
     * The page names the field {@code EnableMacFilter} (not EnableFilter) and
     * the read-only object behind it is the MacFilter instance, which is exactly
     * what add.cgi/del.cgi already accept on this firmware. Writing a field the
     * CGI does not know earns an HTTP 403, so the request carries the switch and
     * the token only - nothing else to reject.
     *
     * @return true when a variant was accepted (HTTP &lt; 400)
     */
    public synchronized boolean setFilterMode(boolean enabled, String token) throws RouterException {
        String on = enabled ? "1" : "0";

        // 1) Submit the page's own form. This carries the exact object path and
        //    the exact field names this firmware expects, so it cannot earn the
        //    403 that a hand-built body did.
        if (!formAction.isEmpty() && !formFields.isEmpty()) {
            StringBuilder body = new StringBuilder();
            String enableField = "";
            for (String[] field : formFields) {
                String name = field[0];
                String lower = name.toLowerCase(java.util.Locale.US);
                if (lower.contains("enable")) {
                    enableField = name;
                    continue;
                }
                if (lower.contains("token")) {
                    continue;
                }
                appendField(body, name, field[1]);
            }
            appendField(body, enableField.isEmpty() ? "EnableMacFilter" : enableField, on);
            appendField(body, "X_HW_Token", token);
            Response r = request("POST", formAction, body.toString());
            GuardLog.i(TAG, "form submit " + formAction + " -> HTTP " + r.code
                    + " (field=" + (enableField.isEmpty() ? "EnableMacFilter" : enableField) + ")");
            if (r.code < 400) {
                return true;
            }
        }

        String[][] attempts = {
                {MAC_FILTER_DOMAIN, "x.EnableMacFilter"},
                {"InternetGatewayDevice.X_HW_Security", "x.EnableMacFilter"},
                {"InternetGatewayDevice.X_HW_Security", "x.EnableFilter"},
        };
        String[] seen = new String[attempts.length];
        for (int i = 0; i < attempts.length; i++) {
            String path = cgiPathFor(attempts[i][0], "/set.cgi", token);
            String body = attempts[i][1] + "=" + on + "&x.X_HW_Token=" + enc(token);
            Response r = request("POST", path, body);
            GuardLog.i(TAG, "set " + attempts[i][0] + " " + attempts[i][1] + "=" + on
                    + " -> HTTP " + r.code);
            seen[i] = attempts[i][0] + "/" + attempts[i][1] + "=" + r.code;
            if (r.code < 400) {
                return true;
            }
            if (r.code == 401 || r.code == 403) {
                // likely a session/permission refusal rather than a bad field:
                // re-signing in once is cheap and rules it out
                login();
            }
        }
        GuardLog.i(TAG, "set.cgi refused by every variant: " + java.util.Arrays.toString(seen));
        return false;
    }

    /**
     * Adds a MAC to the table.
     *
     * The page carries a per-entry {@code MacFilterRight} flag next to
     * {@code MacFilterPolicy}. Omitting it leaves the entry in whatever the
     * firmware treats as the default - which on this box looks like "permitted",
     * i.e. a table entry that politely does nothing. The flag is sent with the
     * entry first, with the two-field body (the one already known to be
     * accepted here) as the fallback.
     */
    public synchronized void addEntry(String mac, String alias, String token) throws RouterException {
        String path = cgiPath("/add.cgi", MAC_FILTER_DOMAIN);
        String name = alias == null ? "" : alias;
        String withRights = "x.SourceMACAddress=" + enc(mac)
                + "&x.DeviceAlias=" + enc(name)
                + "&x.DeviceName=" + enc(name)
                + "&x.MacFilterRight=0"
                + "&x.MacFilterPolicy=0"
                + "&x.X_HW_Token=" + enc(token);
        Response first = request("POST", path, withRights);
        GuardLog.i(TAG, "add with rights -> HTTP " + first.code);
        if (first.code < 400) {
            return;
        }
        String plain = "x.SourceMACAddress=" + enc(mac)
                + "&x.DeviceAlias=" + enc(name)
                + "&x.X_HW_Token=" + enc(token);
        post(path, plain);
        GuardLog.i(TAG, "added filter entry for " + mac + " (plain body)");
    }

    public synchronized void removeEntry(String domain, String token) throws RouterException {
        if (domain == null || domain.isEmpty()) {
            throw new RouterException(RouterException.Kind.ROUTER_STATE,
                    "Router did not give an id for that filter entry");
        }
        String body = enc(domain) + "=&x.X_HW_Token=" + enc(token);
        post(cgiPath("/del.cgi", MAC_FILTER_DOMAIN), body);
        GuardLog.i(TAG, "removed filter entry");
    }

    /**
     * The page's own form field names, for the activity log. This is how we
     * learn what this firmware actually calls the enable switch, instead of
     * guessing the spelling.
     */
    private static String formSummary(String body) {
        if (body == null) {
            return "(empty)";
        }
        StringBuilder sb = new StringBuilder();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?i)(?:name|id)\\s*=\\s*\"([^\"]{1,60})\"")
                .matcher(body);
        int seen = 0;
        while (m.find() && seen < 14) {
            String field = m.group(1);
            if (field.startsWith("hwont") || field.equalsIgnoreCase("token")) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(field);
            seen++;
            if (sb.length() > 380) {
                sb.append(" …");
                break;
            }
        }
        return sb.length() == 0 ? "(no named fields)" : sb.toString();
    }

    private static void appendField(StringBuilder body, String name, String value) {
        if (body.length() > 0) {
            body.append('&');
        }
        String key = name.startsWith("x.") ? name : "x." + name;
        try {
            body.append(URLEncoder.encode(key, "UTF-8")).append('=')
                    .append(URLEncoder.encode(value == null ? "" : value, "UTF-8"));
        } catch (java.io.UnsupportedEncodingException ignored) {
            body.append(key).append('=').append(value == null ? "" : value);
        }
    }

    private String cgiPathFor(String xParam, String cgi, String token) {
        return cgiPath(cgi, xParam);
    }

    private String cgiPath(String cgi, String xParam) {
        String dir = filterDir == null ? FILTER_DIRS[0] : filterDir;
        // Built by hand: '/' must stay literal in RequestFile (the CGI 404s on
        // %2F) and the value is relative to the web root, without a leading '/'.
        String requestFile = (dir + "/macfilter.asp");
        if (requestFile.startsWith("/")) {
            requestFile = requestFile.substring(1);
        }
        return dir + cgi + "?x=" + xParam + "&RequestFile=" + requestFile;
    }

    // ---------------------------------------------------------------- parsing





    // ------------------------------------------------------------------- http

    private static final class Response {
        final int code;
        final String body;

        Response(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }

    private String get(String path) throws RouterException {
        Response r = request("GET", path, null);
        if (sessionLost(r.body) && !path.startsWith("/login")) {
            GuardLog.i(TAG, "session expired during " + path + ", signing in again");
            login();
            r = request("GET", path, null);
        }
        return r.body;
    }

    private static boolean sessionLost(String body) {
        return body != null
                && (body.contains("pageName = \"/\"") || body.contains("pageName='/'"));
    }

    private String post(String path, String form) throws RouterException {
        Response r = request("POST", path, form);
        if (sessionLost(r.body) && !path.startsWith("/login")) {
            GuardLog.i(TAG, "session expired during " + path + ", signing in again");
            login();
            r = request("POST", path, form);
        }
        if (r.code >= 400) {
            GuardLog.i(TAG, "HTTP " + r.code + " from " + path);
            throw new RouterException(RouterException.Kind.UNSUPPORTED,
                    "The router refused that change (HTTP " + r.code + ")");
        }
        return r.body;
    }

    private Response request(String method, String path, String form) throws RouterException {
        pace();
        HttpURLConnection c = null;
        try {
            URL url = new URL(base + path);
            if (!host.equalsIgnoreCase(url.getHost())) {
                throw new RouterException(RouterException.Kind.LAN_ONLY,
                        "Blocked a request that tried to leave the router");
            }
            c = (HttpURLConnection) url.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(5000);
            c.setReadTimeout(10000);
            c.setUseCaches(false);
            c.setRequestMethod(method);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*");
            c.setRequestProperty("Accept-Language", "en-US,en;q=0.8");
            c.setRequestProperty("Referer", base + "/");
            if (cookieHeader != null && !cookieHeader.isEmpty()) {
                c.setRequestProperty("Cookie", cookieHeader);
            }
            if (form != null) {
                byte[] payload = form.getBytes("UTF-8");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                c.setRequestProperty("Origin", base);
                c.setFixedLengthStreamingMode(payload.length);
                OutputStream os = c.getOutputStream();
                os.write(payload);
                os.flush();
                os.close();
            }

            int code = c.getResponseCode();
            captureCookies(c);

            InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String body = is == null ? "" : readAll(is);
            if (body.contains("pageName = \"/\"") && !path.startsWith("/login")) {
                loginAt = 0; // session was kicked (single-session ONT)
            }
            return new Response(code, body);
        } catch (RouterException e) {
            throw e;
        } catch (java.net.SocketTimeoutException e) {
            throw new RouterException(RouterException.Kind.NETWORK, "Router timed out", e);
        } catch (java.net.UnknownHostException e) {
            throw new RouterException(RouterException.Kind.NETWORK,
                    "Router address could not be resolved", e);
        } catch (IOException e) {
            throw new RouterException(RouterException.Kind.NETWORK, describe(e), e);
        } finally {
            if (c != null) {
                c.disconnect();
            }
        }
    }

    private static String describe(Exception e) {
        String m = e.getMessage();
        if (m == null) {
            return "Could not talk to the router";
        }
        if (m.contains("ECONNREFUSED") || m.contains("Connection refused")) {
            return "Router refused the connection - is the web UI enabled?";
        }
        if (m.contains("ENETUNREACH") || m.contains("EHOSTUNREACH")) {
            return "No route to the router - are you connected to its Wi-Fi?";
        }
        return "Could not talk to the router (" + m + ")";
    }

    private void pace() {
        long now = System.currentTimeMillis();
        long wait = MIN_GAP_MS - (now - lastRequestAt);
        if (lastRequestAt > 0 && wait > 0) {
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        lastRequestAt = System.currentTimeMillis();
    }

    private void captureCookies(HttpURLConnection c) {
        try {
            List<String> set = c.getHeaderFields().get("Set-Cookie");
            if (set == null || set.isEmpty()) {
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (String s : set) {
                int semi = s.indexOf(';');
                String pair = semi > 0 ? s.substring(0, semi) : s;
                if (sb.length() > 0) {
                    sb.append("; ");
                }
                sb.append(pair);
            }
            cookieHeader = sb.toString();
        } catch (Exception ignored) {
            // cookies are optional on this platform
        }
    }

    private static String readAll(InputStream is) throws IOException {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream(8192);
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            while ((n = is.read(buf)) > 0) {
                total += n;
                if (total > 4 * 1024 * 1024) {
                    break; // refuse to buffer anything absurd
                }
                bos.write(buf, 0, n);
            }
            return new String(bos.toByteArray(), "UTF-8");
        } finally {
            try {
                is.close();
            } catch (IOException ignored) {
            }
        }
    }

    static String enc(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static String base64(String s) {
        try {
            return android.util.Base64.encodeToString(
                    s.getBytes("UTF-8"), android.util.Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

}
