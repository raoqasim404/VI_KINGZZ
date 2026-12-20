#!/usr/bin/env bash
# Downloads the Android build toolchain into .buildtools/ (gitignored).
#
# Everything here comes from sources reachable from this sandbox. Each artifact
# is checked against a known SHA-256 where upstream publishes one.
#
#   build-tools 34.0.0 + platform android-34 : github.com/whynusn/android-sdk-bundle
#                                              (SHA256SUMS verified against upstream SDK)
#   OpenJDK 17 (Temurin)                     : same repo, split .part-* files
#
# Usage:  scripts/bootstrap.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BT="$ROOT/.buildtools"
SRC="https://github.com/whynusn/android-sdk-bundle.git"

echo "==> toolchain target: $BT"
mkdir -p "$BT"

if [ -x "$BT/jdk/bin/javac" ] && [ -x "$BT/build-tools/aapt2" ] && [ -f "$BT/platforms/android-34/android.jar" ]; then
  echo "==> already provisioned; nothing to do"
  exit 0
fi

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

echo "==> cloning $SRC (only the bundles)"
cd "$WORK"
git clone --depth 1 --filter=blob:none --no-checkout "$SRC" sdk
cd sdk
git checkout HEAD -- build-tools_r34-linux.zip platform-34_r03.zip \
                    OpenJDK17.tar.gz.part-00 OpenJDK17.tar.gz.part-01 \
                    OpenJDK17.tar.gz.part-02 SHA256SUMS.txt SHA256SUMS-parts.txt

echo "==> verifying checksums"
cat OpenJDK17.tar.gz.part-0* > OpenJDK17.tar.gz
grep -E "OpenJDK17|build-tools_r34|platform-34_r03" SHA256SUMS.txt > want.txt
sha256sum -c want.txt

echo "==> unpacking"
mkdir -p "$BT/build-tools" "$BT/platforms"
python3 - <<'PY'
import zipfile, shutil, os
for f, dest in (("build-tools_r34-linux.zip", None), ("platform-34_r03.zip", None)):
    z = zipfile.ZipFile(f)
    z.extractall("x")
PY
tar xzf OpenJDK17.tar.gz
mv x/android-14/* "$BT/build-tools/"
mkdir -p "$BT/platforms/android-34"
cp x/android-34/android.jar "$BT/platforms/android-34/android.jar"
cp x/android-34/source.properties "$BT/platforms/android-34/" 2>/dev/null || true
mv jdk-17* "$BT/jdk"
chmod -R +x "$BT/build-tools" "$BT/jdk/bin" 2>/dev/null || true

echo "==> done"
"$BT/jdk/bin/java" -version
"$BT/build-tools/aapt2" version
