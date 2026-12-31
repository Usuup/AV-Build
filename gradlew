#!/usr/bin/env sh
set -eu
GRADLE_VERSION="9.8.1"
GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
BOOTSTRAP_DIR="$GRADLE_USER_HOME/auto-durability-repair-bootstrap"
GRADLE_HOME="$BOOTSTRAP_DIR/gradle-$GRADLE_VERSION"
GRADLE_BIN="$GRADLE_HOME/bin/gradle"

if [ ! -x "$GRADLE_BIN" ]; then
    mkdir -p "$BOOTSTRAP_DIR"
    ZIP="$BOOTSTRAP_DIR/gradle-$GRADLE_VERSION-bin.zip"
    URL="https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip"
    echo "Gradle $GRADLE_VERSION belum tersedia. Mengunduh distribusi resmi..." >&2
    if command -v curl >/dev/null 2>&1; then
        curl -fL --retry 2 --connect-timeout 20 "$URL" -o "$ZIP"
    elif command -v wget >/dev/null 2>&1; then
        wget -O "$ZIP" "$URL"
    else
        echo "Perlu curl atau wget untuk mengunduh Gradle." >&2
        exit 1
    fi
    if command -v unzip >/dev/null 2>&1; then
        unzip -q -o "$ZIP" -d "$BOOTSTRAP_DIR"
    else
        echo "Perlu unzip untuk mengekstrak Gradle." >&2
        exit 1
    fi
fi

exec "$GRADLE_BIN" "$@"
