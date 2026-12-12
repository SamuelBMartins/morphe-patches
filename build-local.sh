#!/usr/bin/env bash
#
# Builds the patch bundle without Gradle.
#
# This fallback compiles against the patcher bundled in the installed morphe-desktop JAR.
# Use ./gradlew :patches:buildAndroid for the pinned dependencies, patch-class index and
# bundled extension. The Gradle build resolves public dependencies without a GitHub token.
# This fallback does not build or bundle extensions.

set -euo pipefail

cd "$(dirname "$0")"

PATCHER_JAR=/usr/share/java/morphe-desktop/morphe-desktop.jar
OUT_DIR=build-local
MPP="$OUT_DIR/patches.mpp"

# Minimum API level of the Morphe Manager app that loads the dex.
MIN_API=26

[ -f "$PATCHER_JAR" ] || {
    echo "error: $PATCHER_JAR not found; install the morphe-desktop package" >&2
    exit 1
}

sdk=$(mise where android-sdk)
d8=$(find "$sdk/build-tools" -name d8 -type f | sort -V | tail -1)

rm -rf "$OUT_DIR/classes" "$OUT_DIR/dex" "$MPP"
mkdir -p "$OUT_DIR/classes" "$OUT_DIR/dex"

echo "==> Compiling patches"
# The util/ sources are Gradle-only helpers that generate the patch list, so they are skipped.
mapfile -t sources < <(find patches/src/main/kotlin/app -name '*.kt')
mise exec -- kotlinc -jvm-target 11 -classpath "$PATCHER_JAR" -d "$OUT_DIR/classes" "${sources[@]}"

echo "==> Dexing patches"
mapfile -t classes < <(find "$OUT_DIR/classes" -name '*.class')
mise exec -- "$d8" \
    --min-api "$MIN_API" \
    --no-desugaring \
    --classpath "$PATCHER_JAR" \
    --output "$OUT_DIR/dex" \
    "${classes[@]}"

echo "==> Packaging $MPP"
mise exec -- jar --create --file "$MPP" \
    -C "$OUT_DIR/classes" . \
    -C "$OUT_DIR/dex" classes.dex

MORPHE_DATA_DIR="${MORPHE_DATA_DIR:-$PWD/$OUT_DIR/morphe-data}" \
    morphe-desktop list-patches --patches="$MPP" --with-packages
