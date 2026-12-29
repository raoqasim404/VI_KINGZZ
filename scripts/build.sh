#!/usr/bin/env bash
# Builds dist/ViKingzzGuard.apk from source using the toolchain in .buildtools/.
# No Gradle, no network access needed once bootstrap.sh has run.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BT="$ROOT/.buildtools"
B="$BT/build-tools"
PLATFORM="$BT/platforms/android-34/android.jar"
APP="$ROOT/app/src/main"
OUT="$ROOT/build"
DIST="$ROOT/dist"

MIN_SDK=24
TARGET_SDK=34
VERSION_CODE=10
VERSION_NAME="2.8"

export JAVA_HOME="$BT/jdk"
export PATH="$JAVA_HOME/bin:$PATH"
export LD_LIBRARY_PATH="$B/lib64${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"

for t in "$B/aapt2" "$B/zipalign" "$B/apksigner" "$B/lib/d8.jar" "$JAVA_HOME/bin/javac" "$PLATFORM"; do
  [ -e "$t" ] || { echo "missing toolchain piece: $t  (run scripts/bootstrap.sh)"; exit 1; }
done

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex" "$DIST"

echo "==> [1/6] compile resources"
"$B/aapt2" compile --dir "$APP/res" -o "$OUT/res.zip"

echo "==> [2/6] link resources + manifest"
"$B/aapt2" link \
  -o "$OUT/app-unsigned.apk" \
  -I "$PLATFORM" \
  --manifest "$APP/AndroidManifest.xml" \
  -R "$OUT/res.zip" \
  --java "$OUT/gen" \
  --auto-add-overlay \
  --min-sdk-version "$MIN_SDK" \
  --target-sdk-version "$TARGET_SDK" \
  --version-code "$VERSION_CODE" \
  --version-name "$VERSION_NAME"

echo "==> [3/6] compile java"
find "$APP/java" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
"$JAVA_HOME/bin/javac" \
  -source 8 -target 8 \
  -bootclasspath "$PLATFORM" \
  -classpath "$PLATFORM" \
  -encoding UTF-8 \
  -Xlint:-options \
  -d "$OUT/classes" \
  @"$OUT/sources.txt"

echo "==> [4/6] dex"
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$JAVA_HOME/bin/java" -cp "$B/lib/d8.jar" com.android.tools.r8.D8 \
  --release \
  --min-api "$MIN_SDK" \
  --lib "$PLATFORM" \
  --output "$OUT/dex" \
  @"$OUT/classes.txt"

echo "==> [5/6] package + align"
( cd "$OUT/dex" && zip -q "$OUT/app-unsigned.apk" classes.dex )
"$B/zipalign" -f -p 4 "$OUT/app-unsigned.apk" "$OUT/app-aligned.apk"

echo "==> [6/6] sign (v2 + v3) + verify"
KS="$ROOT/scripts/keys/release.p12"
if [ ! -f "$KS" ]; then
  echo "    generating release keystore (first run)"
  mkdir -p "$(dirname "$KS")"
  keytool -genkeypair -keystore "$KS" -storetype PKCS12 \
    -storepass vikingzz -keypass vikingzz -alias vikingzz \
    -keyalg RSA -keysize 4096 -validity 10950 \
    -dname "CN=VI KINGZZ Guard, O=VI KINGZZ, C=PK" >/dev/null
fi

"$B/apksigner" sign \
  --ks "$KS" --ks-pass pass:vikingzz --key-pass pass:vikingzz --ks-key-alias vikingzz \
  --min-sdk-version "$MIN_SDK" \
  --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true \
  --v4-signing-enabled false \
  --out "$DIST/ViKingzzGuard.apk" "$OUT/app-aligned.apk"

# signing is verified with Android's own apksigner (v1 off, v2+v3 on, minSdk 24)
"$B/apksigner" verify --min-sdk-version "$MIN_SDK" --max-sdk-version "$TARGET_SDK" \
  --verbose --print-certs "$DIST/ViKingzzGuard.apk" > "$OUT/verify.txt"
"$B/zipalign" -c -p 4 "$DIST/ViKingzzGuard.apk" >> "$OUT/verify.txt" 2>&1 || true

sed -n '1,12p' "$OUT/verify.txt"
ls -lh "$DIST/ViKingzzGuard.apk"
echo "==> build ok: $DIST/ViKingzzGuard.apk"
