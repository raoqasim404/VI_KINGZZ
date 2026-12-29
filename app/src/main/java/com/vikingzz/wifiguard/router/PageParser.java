package com.vikingzz.wifiguard.router;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scrapers for the two Huawei pages the app needs.
 *
 * These pages do not return JSON: they hand the browser a JavaScript literal
 * full of \xHH-escaped strings which the page's own code eval()s, e.g.
 *
 *   new Array(new stUserDevInfoPTVDF("OPPO\x2dF7","android\x2ddhcp\x2d10",
 *            "192.168.18.11","d2\x3aed\x3afc\x3a13\x3a69\x3a1c", ...), ...)
 *
 * Nothing in this file touches Android, so scripts/test-parser.sh can run the
 * exact same code on a desktop JVM against captured fixtures.
 */
public final class PageParser {

    private static final Pattern P_JS_CALL =
            Pattern.compile("stUserDevInfo[A-Za-z0-9_]*\\(([^)]*)\\)");
    private static final Pattern P_FILTER_ENTRY =
            Pattern.compile("stMacFilter\\s*\\(([^)]*)\\)");
    private static final Pattern P_QUOTED =
            Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern P_HEX_ESC =
            Pattern.compile("\\\\x([0-9a-fA-F]{2})");
    private static final Pattern P_MAC =
            Pattern.compile("(?i)(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}");
    private static final Pattern P_IPV4 =
            Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b");

    private static final Pattern P_ENABLED =
            Pattern.compile("(?:enableFilter|MacFilterRight)\\s*=\\s*'?(\\d)'?");
    private static final Pattern P_MODE =
            Pattern.compile("(?:var\\s+)?\\bMode\\s*=\\s*'?(\\d)'?");
    private static final Pattern P_ENABLE_FILTER =
            Pattern.compile("enableFilter\\s*=\\s*'?(\\d)'?");
    private static final Pattern P_MAC_RIGHT =
            Pattern.compile("MacFilterRight\\s*=\\s*'?(\\d)'?");

    private static final Pattern P_TOKEN_A =
            Pattern.compile("(?is)id=\"hwonttoken\"[^>]*?value=\"([0-9a-fA-F]+)\"");
    private static final Pattern P_TOKEN_B =
            Pattern.compile("(?is)value=\"([0-9a-fA-F]{16,})\"[^>]*?id=\"hwonttoken\"");
    private static final Pattern P_TOKEN_C =
            Pattern.compile("(?is)name=\"onttoken\"[^>]*?value=\"([0-9a-fA-F]+)\"");
    private static final Pattern P_TOKEN_D =
            Pattern.compile("(?is)hwonttoken\\s*[:=]\\s*[\"']([0-9a-fA-F]{8,})[\"']");
    private static final Pattern P_TOKEN_E =
            Pattern.compile("(?is)name=\"x\\.X_HW_Token\"[^>]*?value=\"([^\"]+)\"");

    private PageParser() {
    }

    // ------------------------------------------------------------- devices

    public static List<RouterDevice> parseDevices(String body) {
        List<RouterDevice> out = new ArrayList<RouterDevice>();
        if (body == null || body.isEmpty()) {
            return out;
        }
        Set<String> seen = new LinkedHashSet<String>();
        Matcher m = P_JS_CALL.matcher(body);
        while (m.find()) {
            List<String> args = quotedArgs(m.group(1));
            if (args.size() < 3) {
                continue;
            }
            String name = args.get(0).trim();
            String mac = firstMatch(P_MAC, args);
            String ip = firstMatch(P_IPV4, args);
            if (mac.isEmpty()) {
                continue;
            }
            String key = mac.toLowerCase(Locale.US).replace('-', ':');
            if (!seen.add(key)) {
                continue;
            }
            boolean online = looksOnline(args.size() > 5 ? args.get(5) : "");
            if (!online) {
                for (String a : args) {
                    if (looksOnline(a)) {
                        online = true;
                        break;
                    }
                }
            }
            String kind = args.size() > 2 ? args.get(2) : "";
            out.add(new RouterDevice(name, ip, mac, online, kind));
        }
        return out;
    }

    // -------------------------------------------------------------- filter

    public static FilterState parseFilter(String body) {
        boolean enabled = false;
        boolean whitelist = false;
        List<FilterState.Entry> entries = new ArrayList<FilterState.Entry>();
        if (body == null) {
            return new FilterState(false, false, entries, "");
        }

        String rawEnable = match1(P_ENABLE_FILTER, body);
        String rawRight = match1(P_MAC_RIGHT, body);
        String rawMode = match1(P_MODE, body);
        StringBuilder rawBuilder = new StringBuilder();
        if (!rawEnable.isEmpty()) {
            rawBuilder.append("enableFilter=").append(rawEnable);
        }
        if (!rawRight.isEmpty()) {
            if (rawBuilder.length() > 0) {
                rawBuilder.append(' ');
            }
            rawBuilder.append("MacFilterRight=").append(rawRight);
        }
        if (!rawMode.isEmpty()) {
            if (rawBuilder.length() > 0) {
                rawBuilder.append(' ');
            }
            rawBuilder.append("Mode=").append(rawMode);
        }
        String raw = rawBuilder.toString();

        Matcher e = P_ENABLED.matcher(body);
        if (e.find()) {
            enabled = "1".equals(e.group(1));
        }
        Matcher mo = P_MODE.matcher(body);
        if (mo.find()) {
            whitelist = "1".equals(mo.group(1));
        }

        Matcher fe = P_FILTER_ENTRY.matcher(body);
        while (fe.find()) {
            List<String> args = quotedArgs(fe.group(1));
            String mac = firstMatch(P_MAC, args);
            if (mac.isEmpty()) {
                continue;
            }
            String domain = "";
            String alias = "";
            for (String a : args) {
                String t = a.trim();
                if (P_MAC.matcher(t).matches()) {
                    continue;
                }
                if (t.startsWith("InternetGatewayDevice")) {
                    domain = t;
                } else if (alias.isEmpty() && !t.isEmpty()) {
                    alias = t;
                }
            }
            entries.add(new FilterState.Entry(domain, mac, alias));
        }
        return new FilterState(enabled, whitelist, entries, findToken(body), raw);
    }

    // ------------------------------------------------------------- helpers

    /** Every quoted string argument, with \xHH escapes decoded, in page order. */
    public static List<String> quotedArgs(String blob) {
        List<String> out = new ArrayList<String>();
        Matcher m = P_QUOTED.matcher(blob);
        while (m.find()) {
            out.add(decodeHex(m.group(1)));
        }
        return out;
    }

    public static String decodeHex(String s) {
        if (s == null || s.indexOf('\\') < 0) {
            return s;
        }
        Matcher m = P_HEX_ESC.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            int code = Integer.parseInt(m.group(1), 16);
            m.appendReplacement(sb, Matcher.quoteReplacement(String.valueOf((char) code)));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String match1(Pattern p, String body) {
        Matcher m = p.matcher(body);
        return m.find() ? m.group(1) : "";
    }

    private static String firstMatch(Pattern p, List<String> args) {
        for (String a : args) {
            Matcher m = p.matcher(a);
            if (m.find()) {
                return m.group();
            }
        }
        return "";
    }

    /** The per-page CSRF token every add/set/del call must carry. */
    public static String findToken(String body) {
        if (body == null) {
            return "";
        }
        Pattern[] all = {P_TOKEN_A, P_TOKEN_B, P_TOKEN_C, P_TOKEN_D, P_TOKEN_E};
        for (Pattern p : all) {
            Matcher m = p.matcher(body);
            if (m.find()) {
                return m.group(1);
            }
        }
        return "";
    }

    public static boolean looksOnline(String status) {
        if (status == null) {
            return false;
        }
        String s = status.trim().toLowerCase(Locale.US);
        return s.startsWith("online") || s.equals("up");
    }
}
