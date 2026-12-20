# Building the APK

The APK is produced with the Android SDK's own command line tools — no Gradle, no
Android Studio, no network access after the one-time bootstrap. This keeps the
build reproducible in constrained environments and makes every step visible.

## 1. Toolchain (once)

```bash
scripts/bootstrap.sh
```

Downloads into `.buildtools/` (gitignored):

| Piece | Source | Verified |
|---|---|---|
| Build-tools 34.0.0 (`aapt2`, `d8`, `zipalign`, `apksigner`) | `github.com/whynusn/android-sdk-bundle` | SHA-256 checked against `SHA256SUMS.txt` in that repo; these are the official Google binaries |
| Platform 34 (`android.jar`) | same | same |
| Temurin JDK 17 (`javac`, `java`, `keytool`) | same (split `OpenJDK17.tar.gz.*`) | same |

Nothing else is required: no `sdkmanager`, no `repo` packages, no Google Maven.

## 2. Tests

```bash
scripts/test-parser.sh
```

Compiles `PageParser` with a plain JDK (it has no Android dependencies) and runs
it against captured Huawei page shapes — `\xHH`-escaped `stUserDevInfo*` device
rows, `stMacFilter` entries, and the several token embeddings the firmware family
uses. All 37 assertions must pass before shipping a build.

## 3. Build

```bash
scripts/build.sh
```

Steps, in order:

1. `aapt2 compile` the resources.
2. `aapt2 link` against `android.jar`, generating `R.java` and the binary
   manifest (`minSdk 24`, `targetSdk 34`).
3. `javac -source 8 -target 8 -bootclasspath android.jar`.
4. `d8 --release --min-api 24` → `classes.dex`.
5. Add `classes.dex` to the APK, then `zipalign -p 4` (`resources.arsc` stays
   uncompressed and 4-byte aligned, as Android 11+ requires for targetSdk 30+).
6. `apksigner sign` — v1 **off**, **v2 + v3 on** (min SDK 24, so JAR signing is
   unnecessary), then `apksigner verify` and `zipalign -c` as build gates.

Output: `dist/ViKingzzGuard.apk`, plus `build/verify.txt` with the full signature
report.

## 4. Signing key

`scripts/keys/release.p12` is generated on first build
(alias `vikingzz`, store/key password `vikingzz`, RSA-4096, 30 years) and is
committed so that a later build can be installed *over* an existing one — Android
rejects an update signed with a different key.

To use your own key, replace that file (PKCS#12) and update the four
`vikingzz` references in `scripts/build.sh`. Keep a backup: losing it means
uninstall-before-install for every future update.

## 5. Version bumps

`VERSION_CODE` / `VERSION_NAME` live at the top of `scripts/build.sh`; the
launcher icon can be re-rendered with `python3 scripts/make_icons.py`
(requires Pillow).

## 6. Verifying a build by hand

```bash
.buildtools/build-tools/apksigner verify --min-sdk-version 24 \
  --max-sdk-version 34 --verbose --print-certs dist/ViKingzzGuard.apk
.buildtools/build-tools/aapt2 dump badging dist/ViKingzzGuard.apk
.buildtools/build-tools/zipalign -c -p 4 dist/ViKingzzGuard.apk
```

Expected: `Verifies`, v2 **true**, v3 **true**, v1 false, one signer, and the
package `com.vikingzz.wifiguard` with `sdkVersion 24` / `targetSdkVersion 34`.

## 7. Why no Gradle

Gradle, the Android Gradle Plugin and AndroidX all resolve through Google Maven,
which is not reachable from this build environment. The app deliberately uses
**only platform APIs** (no AndroidX, no Kotlin, no Compose, no third-party
libraries), so the four build tools above are sufficient. That also keeps the APK
at ~134 KB and removes an entire dependency-update surface from a security-
sensitive app.
