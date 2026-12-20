# Security notes

This app touches a network device that holds an admin password, so it is worth
being explicit about what it stores, where it sends things, and what it cannot do.

## Threat model

| Asset | Where it lives | Who could get it |
|---|---|---|
| Router web password | Encrypted blob in app-private SharedPreferences | Only this app, on this device, with the Keystore key |
| Keystore AES key | Android Keystore (`vikingzz.guard.secret.v1`) | Nothing — non-exportable, hardware-backed where available |
| Chosen device MAC | app-private SharedPreferences | This app; it is not a secret (it is broadcast on Wi-Fi anyway) |
| Activity log | RAM only, cleared when the process dies | Nobody; credentials and tokens are redacted before they are stored |

Out of scope: a rooted/hostile device, a malicious keyboard app, or someone
watching your Wi-Fi. Protection against those needs TLS or router-side hardening
that the router itself does not offer.

## Credential handling

* **At rest** — `core/SecretStore.java`: AES-256-GCM, 12-byte random IV per
  write, 128-bit tag, key generated inside the Android Keystore with
  `setRandomizedEncryptionRequired(true)` and never leaves it. If the key is
  invalidated (lock screen changed, restore from another device), the stored blob
  is dropped instead of failing open.
* **In transit** — the router's web UI only speaks plain HTTP, so the password is
  base64-encoded (that is the router's own login encoding, not a security
  control). What protects it is *where the bytes are allowed to go*:
  `core/LanGuard.java` refuses any destination that is not a private IPv4 address
  (10/8, 172.16/12, 192.168/16, 169.254/16, 127/8), and `HuaweiClient` refuses
  every request whose host is not exactly the configured router, does not follow
  redirects, and caps response bodies at 4 MiB. There is no internet endpoint in
  the app at all.
* **In memory / logs** — the password is never logged. `core/GuardLog.java`
  rewrites `PassWord=…`, `x.X_HW_Token=…`, `hwonttoken` values and
  `password: …` patterns to `<redacted>` / `<token>` before a line is stored, so
  the diagnostics screen and the "Copy log" button are safe to share.
* **On screen** — `SetupActivity` and `DiagnosticsActivity` set
  `FLAG_SECURE`: no screenshots, no screen recording, no thumbnail in Recents.
* **Backup** — `android:allowBackup="false"`, `fullBackupContent=false` and a
  `data_extraction_rules` that excludes every domain, so credentials are never
  copied to Google Drive or to a new phone.

## Deliberate trade-offs

1. **Cleartext traffic is enabled** (`android:usesCleartextTraffic="true"`).
   The router serves HTTP only; without this the app could not talk to it. The
   compensating control is the hard-coded private-address restriction above,
   which is stricter than a network-security-config domain allow-list because it
   is enforced in code for every request, not just at URL-parsing time.
2. **First-run values are baked into the APK** (`core/BootDefaults.java`).
   They exist so the app is usable in one tap without typing a Wi-Fi admin
   password on a phone keyboard. Anyone who has the APK can read them with
   `strings`. Once you confirm the setup screen they are stored only in the
   encrypted vault, and *Forget router & device* wipes the vault and stops the
   defaults from coming back. To build a version with no baked-in credentials,
   set `BootDefaults.PREFILL = false` and rebuild.
3. **The signing keystore is committed** (`scripts/keys/release.p12`,
   password `vikingzz`). It is a self-signed sideload key, not a Play key. It is
   committed on purpose: without the same key you cannot install an update over
   an existing install. It cannot be used to read anything on your phone; its
   only value is "this APK is an update of that APK".

## Permissions and why

| Permission | Reason |
|---|---|
| `INTERNET` | Talk to the router on your LAN. No other use. |
| `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Warn when you are not on Wi-Fi and to detect a subnet mismatch. |
| `VIBRATE` | Haptic tick on the orb and the tile. |
| `USE_BIOMETRIC` | Only used if you switch on *Require unlock*. |

No location permission is requested (SSID is not read), no contacts, no storage,
no SMS, no accessibility service, no device-admin, no root.

## What the app cannot do

* It cannot block a device that is not on the router it is logged into.
* It cannot read traffic, install certificates, or act as a proxy.
* It cannot change anything on the other phone; the block is enforced by the
  router's MAC filter.
* It does not survive the router being factory-reset (you would re-run setup).

## Hardening checklist for a rebuild

```bash
# 1. no baked-in credentials
sed -i 's/PREFILL = true/PREFILL = false/' \
  app/src/main/java/com/vikingzz/wifiguard/core/BootDefaults.java

# 2. your own signing key
scripts/build.sh            # first run generates scripts/keys/release.p12;
                            # replace it with your own and keep it offline

# 3. verify the signature yourself
.buildtools/build-tools/apksigner verify --print-certs dist/ViKingzzGuard.apk
```

## Reporting

This is a personal, single-user build; there is no security contact. If you
intend to distribute it, rotate the signing key, remove `BootDefaults`, and add a
TLS-terminating reverse proxy on the router side before shipping.
