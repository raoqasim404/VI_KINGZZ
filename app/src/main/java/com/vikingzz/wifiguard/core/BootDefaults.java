package com.vikingzz.wifiguard.core;

/**
 * First-run values so the app is usable in one tap.
 *
 * SECURITY NOTE — read this before shipping this app to anyone else:
 * these strings are compiled into the APK in plain text. They exist so that
 * *this* phone can be set up without typing a Wi-Fi admin password on a touch
 * keyboard. As soon as the setup screen is confirmed, the values are moved into
 * the Keystore-backed vault (see {@link SecretStore}) and are never read from
 * here again. "Forget everything" in Diagnostics wipes the vault.
 *
 * To build a version with no baked-in credentials, set PREFILL to false.
 */
public final class BootDefaults {

    public static final boolean PREFILL = true;

    /** Huawei ONT management address on this network. */
    public static final String HOST = "192.168.18.1";

    /** Router web account (the ISP "end-user" account). */
    public static final String USER = "Epuser";

    /** Router web password. Sent only to HOST, over the local network. */
    public static final String PASSWORD = "mrrajasaab2006#";

    /** The phone we want to be able to cut off: OPPO F7 on Wi-Fi. */
    public static final String TARGET_NAME = "OPPO-F7";
    public static final String TARGET_MAC = "d2:ed:fc:13:69:1c";
    public static final String TARGET_IP = "192.168.18.11";

    private BootDefaults() {
    }
}
