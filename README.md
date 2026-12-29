# VI KINGZZ Guard

One button that cuts your OPPO F7 off the Wi-Fi — and one tap to let it back on.

No login screen. No setup. It is already pointed at your router
(`192.168.18.1`) and at the phone you want to control
(`OPPO-F7`, `192.168.18.11`). Install it, open it, press the green button.

![Home screen, device allowed](docs/preview-allowed.png)
![Home screen, device blocked](docs/preview-blocked.png)

**Green = the phone can use the Wi-Fi. Red = it cannot.** That colour change is
the entire feedback model. The previews above are rendered from the same
geometry, type sizes and palette the Java views use
(`scripts/preview_ui.py`); the APK is the real thing.

```
┌────────────────────────────────────────┐
│  VI KINGZZ                         ⟳   │
│                                        │
│              OPPO F7                   │
│        192.168.18.11 · D2:ED:…:1C      │
│                                        │
│              ╭──────────╮              │
│             │     ⏻      │             │
│             │            │             │
│              ╰──────────╯              │
│                                        │
│               ALLOWED                  │
│      Tap to cut OPPO F7 off the Wi-Fi. │
│                                        │
│      ● Router 192.168.18.1 · connected │
│                                        │
│           Made by Rao Qasim            │
└────────────────────────────────────────┘
```

White paper, near-black type, one saturated colour that only ever means state.
The button is the only thing you can get wrong, and it is the size of your thumb.

## Installation

**Download (Pick one.)**

| Where | Link |
|---|---|
| Google Drive (easiest on the phone) | <https://drive.google.com/file/d/1CXrba_k9dzKdclagfUOLTt2Hn3dsq7T9/view> |
| GitHub, direct file | <https://github.com/raoqasim404/VI_KINGZZ/raw/arena/541b1767-vi-kingzz/dist/ViKingzzGuard.apk> |

Open the link in Chrome on the phone and download; from Drive, tap the file
first and use the download icon in the top-right. Either way you end up with
one file: `ViKingzzGuard.apk` (about 114 KB).

SHA-256 of the published build:
`286b27ed795ea25a7ad3da31b9425801d8cd737938c0882ac4ed99ddd81f837d`
(version 2.8, versionCode 10). If you can, check it before installing:

```bash
sha256sum ViKingzzGuard.apk
```

1. Tap the downloaded file. Android asks to allow installs from Chrome (or your
   file manager) the first time — allow it, then tap **Install**.
   *Play Protect may say "unrecognised app developer" because the app is
   self-signed. Tap **Install anyway** / **More details → Install anyway**.*
2. Open **VI KINGZZ Guard**.
3. Press the button. The phone must be on the same Wi-Fi as the router; there is
   nothing else to do — no account, no password, no device picking.

Requires Android 7.0 (API 24) or newer. Signed with a 4096-bit RSA key
(`CN=VI KINGZZ Guard, O=VI KINGZZ, C=PK`), APK Signature Scheme v2 + v3.

## Use

* **Green button** → tap it, it turns red, the label reads `BLOCKED`, and the
  OPPO has no internet. The phone stays connected to Wi-Fi but cannot reach
  anything past the router.
* **Red button** → tap it, it turns green, `ALLOWED`, and the OPPO is back online.
* **⟳ (top right)** → ask the router again. The app also does this every time you
  open it, so what you see is the router's real state, not a guess.
* **Quick Settings tile** — pull the shade down twice, edit tiles, add
  **Wi-Fi Guard**. Same toggle, without opening the app.
* **Long-press the button, ⟳, or the credit line** → settings: the live activity
  log, the optional "require unlock" switch, the device list, and
  "forget everything". Nothing there is needed for normal use.

Everything the home screen shows comes from the router itself: the device name,
its IP, whether it is online, and whether it is in the block list.

## How to tell it worked

The router's MAC filter is enforced when a device **joins** the network, so a
phone that was already connected keeps the session it had. The app cannot kick
it off the radio - only the router can - so after you press the button:

1. On the OPPO, turn Wi-Fi **off**, wait three seconds, turn it **on**.
2. Watch what happens:
   * cannot join the network at all → blocked at the Wi-Fi level;
   * joins, but says **Connected, no internet** → blocked at the internet level;
   * joins and browses normally → the rule is not being enforced, and the app's
     activity log will say why.

The app tells you what the router reports: if the button is red and the line
under it says *"… is still connected"*, the router still lists the phone as
online. If it says *"… is off the Wi-Fi"*, the phone has no session left.

The OPPO publishes a **randomised MAC** on this network (`D2:ED:…` is a
locally-administered address), which Android can change on its own. The app
follows the device by name when that happens and re-targets the block
automatically.

**Long-press the button → the activity log** records the filter page that
answered, the raw `enableFilter` / `MacFilterRight` / `Mode` values, the whole
device list the router returned, and the filter entries. "Copy" puts all of it
on the clipboard.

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
  ui/       Home (the button), device picker, settings; custom-drawn views,
            light theme tokens in Ui.java
  qs/       Quick Settings tile
  res/      strings, theme, vector icons, launcher icons
dist/       installable, signed APK
scripts/    bootstrap, build, parser tests, icon + UI preview rendering
```
