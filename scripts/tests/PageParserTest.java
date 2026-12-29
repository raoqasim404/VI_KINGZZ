import com.vikingzz.wifiguard.router.FilterState;
import com.vikingzz.wifiguard.router.PageParser;
import com.vikingzz.wifiguard.router.RouterDevice;

import java.util.List;

/**
 * Runs the real parser code against page shapes captured from Huawei HG-series
 * ONTs. Compiled and executed on a desktop JVM - no emulator needed.
 */
public final class PageParserTest {

    private static int failures = 0;

    public static void main(String[] args) {
        deviceList();
        deviceListEmpty();
        deviceListAlternateConstructor();
        filterDisabled();
        filterEnabledBlacklist();
        filterEnabledWhitelist();
        tokenVariants();
        rawSwitches();
        hexEscapes();
        if (failures > 0) {
            System.out.println("\n" + failures + " FAILURE(S)");
            System.exit(1);
        }
        System.out.println("\nall parser tests passed");
    }

    // ------------------------------------------------------------- fixtures

    private static void deviceList() {
        // shape of html/bbsp/userdevinfo/getuserdevinfo.asp (values \xHH-escaped)
        String page =
                "new Array(new stUserDevInfoPTVDF(\"OPPO\\x2dF7\",\"android\\x2ddhcp\\x2d10\","
                        + "\"192.168.18.11\",\"d2\\x3aed\\x3afc\\x3a13\\x3a69\\x3a1c\","
                        + "\"fe80\\x3a\\x3a1\",\"Online\",\"SSID1\",\"0 hour 12 minutes\","
                        + "\"2802\",\"InternetGatewayDevice.Hosts.Host.3\"),"
                        + "new stUserDevInfoPTVDF(\"Galaxy\\x2dA54\",\"android\\x2ddhcp\\x2d5\","
                        + "\"192.168.18.7\",\"6a\\x3a11\\x3a22\\x3a33\\x3a44\\x3a55\","
                        + "\"\",\"Offline\",\"SSID1\",\"1 hour\",\"10\","
                        + "\"InternetGatewayDevice.Hosts.Host.4\"));";

        List<RouterDevice> devices = PageParser.parseDevices(page);
        check("device count", devices.size() == 2);
        RouterDevice oppo = devices.get(0);
        check("name decoded", "OPPO-F7".equals(oppo.name));
        check("ip", "192.168.18.11".equals(oppo.ip));
        check("mac decoded", "d2:ed:fc:13:69:1c".equals(oppo.mac));
        check("online", oppo.online);
        check("second offline", !devices.get(1).online);
        check("second mac", "6a:11:22:33:44:55".equals(devices.get(1).mac));
        check("avatar initial", "O".equals(oppo.initial()));
    }

    private static void deviceListEmpty() {
        check("empty page", PageParser.parseDevices("<html>no devices</html>").isEmpty());
        check("null page", PageParser.parseDevices(null).isEmpty());
    }

    private static void deviceListAlternateConstructor() {
        // older firmware omits the tr-069 path and uses stUserDevInfo(...)
        String page = "new Array(new stUserDevInfo(\"DESKTOP\\x2dPC\",\"lan\",\"192.168.18.20\","
                + "\"00\\x3a1a\\x3a2b\\x3a3c\\x3a4d\\x3a5e\",\"\",\"Online\"));";
        List<RouterDevice> d = PageParser.parseDevices(page);
        check("alternate ctor count", d.size() == 1);
        check("alternate mac", "00:1a:2b:3c:4d:5e".equals(d.get(0).mac));
        check("alternate online", d.get(0).online);
    }

    private static void filterDisabled() {
        String page =
                "<html><head><script>\n"
                        + "var enableFilter = '0';\n"
                        + "var Mode = '0';\n"
                        + "var FilterList = new Array(new stMacFilter("
                        + "\"InternetGatewayDevice.X_HW_Security.MacFilter.1\","
                        + "\"aa\\x3abb\\x3acc\\x3add\\x3aee\\x3aff\",\"Old Phone\"));\n"
                        + "</script></head><body>\n"
                        + "<input type=\"hidden\" id=\"hwonttoken\" value=\"8f2c19ad77b3e04f\" />\n"
                        + "</body></html>";
        FilterState st = PageParser.parseFilter(page);
        check("disabled", !st.enabled);
        check("blacklist", !st.whitelist);
        check("one entry", st.entries.size() == 1);
        check("entry domain",
                "InternetGatewayDevice.X_HW_Security.MacFilter.1".equals(st.entries.get(0).domain));
        check("entry mac", "aa:bb:cc:dd:ee:ff".equals(st.entries.get(0).mac));
        check("entry alias", "Old Phone".equals(st.entries.get(0).alias));
        check("token", "8f2c19ad77b3e04f".equals(st.token));
        check("not blocked when filter off", !st.isBlocked("aa:bb:cc:dd:ee:ff"));
    }

    private static void filterEnabledBlacklist() {
        String page = "var enableFilter = '1';\nvar Mode = '0';\n"
                + "<input type=\"hidden\" id=\"hwonttoken\" value=\"0011aabb\" />\n"
                + "new Array(new stMacFilter(\"InternetGatewayDevice.X_HW_Security.MacFilter.2\","
                + "\"D2:ED:FC:13:69:1C\",\"OPPO-F7\"));";
        FilterState st = PageParser.parseFilter(page);
        check("enabled", st.enabled);
        check("blacklist mode", !st.whitelist);
        check("target blocked (case-insensitive, lower in filter)",
                st.isBlocked("d2:ed:fc:13:69:1c"));
        check("other not blocked", !st.isBlocked("11:22:33:44:55:66"));
    }

    private static void filterEnabledWhitelist() {
        String page = "var enableFilter='1';\nvar Mode='1';\n"
                + "<input id=\"hwonttoken\" value=\"deadbeef\">\n"
                + "stMacFilter(\"InternetGatewayDevice.X_HW_Security.MacFilter.1\","
                + "\"11:22:33:44:55:66\",\"Allowed\");";
        FilterState st = PageParser.parseFilter(page);
        check("whitelist enabled", st.enabled && st.whitelist);
        check("listed device allowed", !st.isBlocked("11:22:33:44:55:66"));
        check("unlisted device blocked", st.isBlocked("d2:ed:fc:13:69:1c"));
        check("token (attribute order swapped)", "deadbeef".equals(st.token));
    }

    private static void tokenVariants() {
        check("onttoken name attr", "abc12345".equals(
                PageParser.findToken("<input type=\"hidden\" name=\"onttoken\" value=\"abc12345\">")));
        check("js assignment", "0123456789abcdef".equals(
                PageParser.findToken("var hwonttoken = '0123456789abcdef';")));
        check("x.X_HW_Token input", "xyz".equals(
                PageParser.findToken("<input name=\"x.X_HW_Token\" value=\"xyz\">")));
        check("no token", "".equals(PageParser.findToken("<html></html>")));
    }

    /** The switches a pasted log has to show verbatim, both firmware spellings. */
    private static void rawSwitches() {
        String both = "var enableFilter = '0';\nvar MacFilterRight = '1';\nvar Mode = '1';\n"
                + "<input id=\"hwonttoken\" value=\"deadbeefcafe\" />";
        FilterState st = PageParser.parseFilter(both);
        check("raw has enableFilter", st.raw.contains("enableFilter=0"));
        check("raw has MacFilterRight", st.raw.contains("MacFilterRight=1"));
        check("raw has Mode", st.raw.contains("Mode=1"));
        check("raw drives describe", st.describe().contains("enableFilter=0"));
        check("first spelling wins", !st.enabled);
        check("whitelist parsed", st.whitelist);
        check("no entries", st.entries.isEmpty());

        FilterState empty = PageParser.parseFilter("<html></html>");
        check("empty raw", "".equals(empty.raw));
        check("empty describe", !empty.describe().contains("("));
    }

    private static void hexEscapes() {
        check("decode dash", "OPPO-F7".equals(PageParser.decodeHex("OPPO\\x2dF7")));
        check("decode colons", "a:b".equals(PageParser.decodeHex("a\\x3ab")));
        check("plain untouched", "plain".equals(PageParser.decodeHex("plain")));
        check("uppercase hex", "A-B".equals(PageParser.decodeHex("A\\x2DB")));
    }

    // ---------------------------------------------------------------- utils

    private static void check(String what, boolean ok) {
        if (ok) {
            System.out.println("  ok    " + what);
        } else {
            failures++;
            System.out.println("  FAIL  " + what);
        }
    }
}
