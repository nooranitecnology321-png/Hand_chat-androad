#!/usr/bin/env bash
# JVM logic tests (no Android needed): Json, Core, L, FirebaseApi compile check.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
JAVA_HOME="${JAVA_HOME:-$ROOT/toolchain/jdk}"
if [ ! -x "$JAVA_HOME/bin/javac" ]; then
  JAVA_HOME="$HOME/workspace/android-hesab/toolchain/jdk"
fi
OUT="$(mktemp -d)"
SRC="$ROOT/src/com/noorani/haandchat"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -d "$OUT" \
  "$SRC/Json.java" "$SRC/Core.java" "$SRC/L.java" "$SRC/FirebaseApi.java" \
  "$SRC/DefaultConfig.java" \
  "$ROOT/tests/CoreTest.java"
"$JAVA_HOME/bin/java" -cp "$OUT" com.noorani.haandchat.CoreTest
