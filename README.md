# VI KINGZZ Guard

One button that cuts a chosen phone off your Wi-Fi — and one tap to let it back on.

Built for a Huawei ONT/router at `192.168.18.1` (the ISP-provided box in most
Huawei/PTCL-style installations), talking to the same web interface the router's
own admin page uses. It does not need root, a special app on the other phone, or
any cloud service.

![Home screen, device allowed](docs/preview-allowed.png)
![Home screen, device blocked](docs/preview-blocked.png)

*(Design previews rendered from the same geometry and palette as the Java
views — see `scripts/preview_ui.py`. The APK is the real thing.)*

```
┌──────────────────────────────────────┐
│  VI KINGZZ                    ⟳  ⚙  │
│                                      │
│  Wi-Fi Guard                         │
│  Cut one device off your Wi-Fi.      │
│                                      │
│              ╭────────╮              │
│             │          │             │
│             │   ⏻      │   ← tap me  │
│             │          │             │
│              ╰────────╯              │
│               BLOCKED                │
│      Tap the orb to let it back on.  │
│                                      │
│  ┌────────────────────────────────┐  │
│  │ (O) OPPO-F7            ● online│  │
│  │     192.168.18.11 · D2:ED:…:1C │  │
│  └────────────────────────────────┘  │
│  ┌────────────────────────────────┐  │
│  │ ((•)) Router  192.168.18.1  OK │  │
│  └────────────────────────────────┘  │
└──────────────────────────────────────┘
```

## Install

1. Copy `dist/ViKingzzGuard.apk` to the phone (USB, Google Drive, Telegram —
   anything), or download it directly on the phone.
2. Tap the file. Android asks to allow installs from that app the first time —
   allow it, then tap **Install**.
   *Play Protect may show "unrecognised app developer" because this is
   self-signed; that is expected for a sideloaded app. Tap "Install anyway".*
3. Open **VI KINGZZ Guard**. It is already pre-configured for your router and
   for `OPPO-F7`.

Requires Android 7.0 (API 24) or newer. The phone must be on the same Wi-Fi as
the router.

## Use

* **Tap the orb** → the device is cut off. The orb turns red and says `BLOCKED`.
* **Tap again** → it is allowed back on. The orb turns mint and says `ALLOWED`.
* **Quick Settings tile** — pull down the notification shade twice, edit tiles,
  add **Wi-Fi Guard**. One tap from anywhere, no need to open the app.
* **Device card** — tap to switch which device is controlled (the router's own
  device list is shown, with the OPPO pre-marked).
* **⚙ / slider icon** — settings, the live activity log, and the optional
  "Require unlock" switch.

First run (if the prefilled details were wiped) asks for the router address,
username and password once, verifies them against the router, and then never
asks again.

## How the block actually works

The app signs into the router's web UI the same way a browser does and edits the
router's **MAC filter** — the same list the router's own *Security → MAC Filter*
page edits:

* on "block": ensure filtering is **on**, mode is **block listed**, and add
  `D2:ED:FC:13:69:1C` (your OPPO F7) to the list;
* on "allow": remove that entry, and switch filtering back off if the app was the
  one that switched it on and nothing else is blocked;
* every change is **re-read from the router** afterwards. "The router said OK"
  is not treated as success on this hardware.

Because it is a MAC filter, the block survives the phone rebooting or rejoining
the Wi-Fi, and it is enforced by the router, not by the app.

The protocol details (login token flow, `\xHH`-escaped JS pages, CGI paths) are
implemented in `app/src/main/java/com/vikingzz/wifiguard/router/` and are
unit-tested against captured page shapes (`scripts/test-parser.sh`).

## Security in one paragraph

The router password is encrypted with an AES-256-GCM key held in this phone's
hardware-backed Android Keystore; it is never written in plain text, never
leaves the device, and is only ever sent to a private (RFC 1918) address over
your own Wi-Fi — the app refuses any other destination, refuses redirects, and
redacts credentials and tokens from its own log. Screenshots are blocked on the
setup and settings screens, backups are disabled, there is no analytics and no
network permission use beyond your LAN. Details, including the one deliberate
trade-off (prefilled first-run values are readable inside the APK), are in
[SECURITY.md](SECURITY.md).

## Limits worth knowing

* **Firmware differences.** ISP-customised Huawei firmware occasionally hides the
  MAC filter from the "end-user" account. If the app reports *"Not supported by
  this router"* or *"Router refused the change"*, open the router's own page →
  *Security → MAC Filter*, and check that the `Epuser` account can reach that
  page. The activity log (⚙) shows exactly which request failed.
* **MAC randomisation.** If the other phone starts using a random MAC per network
  (Android 10+ privacy feature), its address changes and the block no longer
  matches. Fix: on that phone turn off "Randomized MAC" for this network, or
  re-pick the device in this app.
* **Single web session.** These ONTs allow one admin session at a time, so while
  the app is talking to the router, an open browser session on
  `192.168.18.1` may get kicked out. It recovers on the next page load.
* **Wi-Fi only.** The app is a LAN tool; it cannot block anything while you are
  away from the network.

To undo everything manually, open `http://192.168.18.1`, sign in as `Epuser`,
go to *Security → MAC Filter* and delete the `OPPO-F7` entry.

## Build

No Gradle, no Android Studio: see [BUILD.md](BUILD.md). Short version:

```bash
scripts/bootstrap.sh      # fetch JDK + build-tools 34 + android-34 (once)
scripts/test-parser.sh    # unit-test the router page parsers
scripts/build.sh          # -> dist/ViKingzzGuard.apk
```

## Layout

```
app/src/main/AndroidManifest.xml
app/src/main/java/com/vikingzz/wifiguard/
  core/     Keystore vault, prefs, logging, LAN address guard, threading
  router/   Huawei web-UI client, page parsers, block/unblock orchestration
  ui/       Home (the orb), setup, device picker, settings; custom-drawn views
  qs/       Quick Settings tile
  res/      strings, theme, vector icons, launcher icons
dist/       installable, signed APK
scripts/    bootstrap, build, parser tests, icon rendering
```
