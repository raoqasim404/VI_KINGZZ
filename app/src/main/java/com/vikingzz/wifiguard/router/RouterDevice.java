package com.vikingzz.wifiguard.router;

/** One row of the router's "User Device Information" list. */
public final class RouterDevice {

    public final String name;
    public final String ip;
    public final String mac;
    public final boolean online;
    public final String kind;

    public RouterDevice(String name, String ip, String mac, boolean online, String kind) {
        this.name = name == null ? "" : name;
        this.ip = ip == null ? "" : ip;
        this.mac = mac == null ? "" : mac;
        this.online = online;
        this.kind = kind == null ? "" : kind;
    }

    /** First letter for the avatar bubble. */
    public String initial() {
        String n = name.trim();
        if (n.isEmpty()) {
            return "?";
        }
        return n.substring(0, 1).toUpperCase(java.util.Locale.US);
    }
}
