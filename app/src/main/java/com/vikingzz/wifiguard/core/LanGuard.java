package com.vikingzz.wifiguard.core;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;

import com.vikingzz.wifiguard.router.RouterException;

import java.net.InetAddress;
import java.util.regex.Pattern;

/**
 * Hard limits on where router credentials are allowed to travel.
 *
 * The router speaks plain HTTP on a private address, so instead of relying on
 * TLS we make sure the destination can only ever be a private/LAN address on
 * the same network we are attached to. Anything else is refused before a single
 * byte of the password is written.
 */
public final class LanGuard {

    private static final Pattern IPV4 = Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");

    private LanGuard() {
    }

    /** Strips scheme, path, port and whitespace from user input; returns a bare host. */
    public static String normalizeHost(String raw) {
        if (raw == null) {
            return "";
        }
        String h = raw.trim();
        int i = h.indexOf("://");
        if (i >= 0) {
            h = h.substring(i + 3);
        }
        int slash = h.indexOf('/');
        if (slash >= 0) {
            h = h.substring(0, slash);
        }
        int colon = h.indexOf(':');
        if (colon >= 0) {
            h = h.substring(0, colon);
        }
        return h.trim();
    }

    public static boolean isPrivateV4(String ip) {
        if (ip == null) {
            return false;
        }
        java.util.regex.Matcher m = IPV4.matcher(ip.trim());
        if (!m.matches()) {
            return false;
        }
        int a, b;
        try {
            a = Integer.parseInt(m.group(1));
            b = Integer.parseInt(m.group(2));
            int c = Integer.parseInt(m.group(3));
            int d = Integer.parseInt(m.group(4));
            if (a > 255 || b > 255 || c > 255 || d > 255) {
                return false;
            }
        } catch (NumberFormatException e) {
            return false;
        }
        if (a == 10) return true;                       // 10/8
        if (a == 172 && b >= 16 && b <= 31) return true; // 172.16/12
        if (a == 192 && b == 168) return true;           // 192.168/16
        if (a == 169 && b == 254) return true;           // link-local
        if (a == 127) return true;                       // loopback (adb reverse etc.)
        return false;
    }

    /**
     * Throws unless {@code host} resolves exclusively to private IPv4 space.
     * Called by the router client before every session is created.
     */
    public static void assertLanTarget(String host) throws RouterException {
        if (host == null || host.isEmpty()) {
            throw new RouterException(RouterException.Kind.LAN_ONLY, "Router address is empty");
        }
        if (IPV4.matcher(host).matches()) {
            if (!isPrivateV4(host)) {
                throw new RouterException(RouterException.Kind.LAN_ONLY,
                        "Refusing to contact " + host + ": not a private network address");
            }
            return;
        }
        try {
            InetAddress[] all = InetAddress.getAllByName(host);
            if (all.length == 0) {
                throw new RouterException(RouterException.Kind.LAN_ONLY, "Could not resolve " + host);
            }
            for (InetAddress a : all) {
                String ip = a.getHostAddress();
                if (ip != null && ip.startsWith("/")) {
                    ip = ip.substring(1);
                }
                if (!isPrivateV4(ip)) {
                    throw new RouterException(RouterException.Kind.LAN_ONLY,
                            "Refusing to contact " + host + " (" + ip + "): not a private network address");
                }
            }
        } catch (RouterException e) {
            throw e;
        } catch (Exception e) {
            throw new RouterException(RouterException.Kind.LAN_ONLY, "Could not resolve " + host);
        }
    }

    public static boolean onWifi(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) {
                return false;
            }
            Network n = cm.getActiveNetwork();
            if (n == null) {
                return false;
            }
            NetworkCapabilities caps = cm.getNetworkCapabilities(n);
            return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        } catch (Exception e) {
            return false;
        }
    }

    /** Best-effort local Wi-Fi IPv4 address, or "" when unknown. */
    @SuppressWarnings("deprecation")
    public static String localWifiIp(Context c) {
        try {
            WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm == null || wm.getConnectionInfo() == null) {
                return "";
            }
            int ip = wm.getConnectionInfo().getIpAddress();
            if (ip == 0) {
                return "";
            }
            return ((ip & 0xff)) + "." + ((ip >> 8) & 0xff) + "." + ((ip >> 16) & 0xff) + "." + ((ip >> 24) & 0xff);
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean sameSlash24(String a, String b) {
        String x = prefix24(a);
        String y = prefix24(b);
        return !x.isEmpty() && x.equals(y);
    }

    private static String prefix24(String ip) {
        if (ip == null) {
            return "";
        }
        String[] parts = ip.split("\\.");
        if (parts.length != 4) {
            return "";
        }
        return parts[0] + "." + parts[1] + "." + parts[2];
    }
}
