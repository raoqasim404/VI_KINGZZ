#!/usr/bin/env bash
# Compiles the router page parsers with a plain JDK (no Android SDK needed)
# and runs them against captured page fixtures.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
JAVA_BIN="${JAVA_BIN:-$ROOT/.buildtools/jdk/bin/java}"
JAVAC_BIN="${JAVAC_BIN:-$ROOT/.buildtools/jdk/bin/javac}"
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT

SRC="$ROOT/app/src/main/java/com/vikingzz/wifiguard/router"
"$JAVAC_BIN" -d "$OUT" \
  "$SRC/PageParser.java" "$SRC/RouterDevice.java" "$SRC/FilterState.java" \
  "$SRC/RouterException.java" "$ROOT/scripts/tests/PageParserTest.java"
"$JAVA_BIN" -cp "$OUT" PageParserTest
