#!/usr/bin/env sh
set -eu
GRADLE_VERSION="9.7.1"
GRADLE_SHA256="acd53f1edaf02f1a8ff99879f8a34b302661a057d9b063ae9e35b552f804d20a"
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
DIST_ROOT="$ROOT/.gradle-dist"
GRADLE_HOME="$DIST_ROOT/gradle-$GRADLE_VERSION"
GRADLE_BIN="$GRADLE_HOME/bin/gradle"
ZIP="$DIST_ROOT/gradle-$GRADLE_VERSION-bin.zip"
if [ ! -x "$GRADLE_BIN" ]; then
  mkdir -p "$DIST_ROOT"
  echo "[Sleep] Downloading Gradle $GRADLE_VERSION..."
  if command -v curl >/dev/null 2>&1; then
    curl -fL "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$ZIP"
  elif command -v wget >/dev/null 2>&1; then
    wget -O "$ZIP" "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip"
  else
    echo "curl or wget is required." >&2; exit 1
  fi
  ACTUAL="$(sha256sum "$ZIP" | awk '{print $1}')"
  [ "$ACTUAL" = "$GRADLE_SHA256" ] || { echo "Gradle checksum mismatch" >&2; exit 1; }
  unzip -q -o "$ZIP" -d "$DIST_ROOT"
  rm -f "$ZIP"
fi
exec "$GRADLE_BIN" "$@"
