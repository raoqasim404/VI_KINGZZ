package com.vikingzz.wifiguard.router;

/** A failure that is safe to show to a non-technical user. */
public class RouterException extends Exception {

    public enum Kind {
        /** Destination is not on the local network (refused on purpose). */
        LAN_ONLY,
        /** Router could not be reached at all. */
        NETWORK,
        /** Router rejected the username/password. */
        AUTH,
        /** Page layout was not recognised - firmware differs. */
        PARSING,
        /** Router said no, or the change did not stick. */
        ROUTER_STATE,
        /** This firmware does not expose MAC filtering over the web UI. */
        UNSUPPORTED
    }

    public final Kind kind;

    public RouterException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public RouterException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    /** Friendly title for the UI. */
    public String title() {
        switch (kind) {
            case LAN_ONLY:
                return "Not on your Wi-Fi";
            case NETWORK:
                return "Cannot reach the router";
            case AUTH:
                return "Router login failed";
            case PARSING:
                return "Unsupported router page";
            case ROUTER_STATE:
                return "Router refused the change";
            case UNSUPPORTED:
            default:
                return "Not supported by this router";
        }
    }
}
