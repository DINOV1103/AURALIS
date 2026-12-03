#!/usr/bin/env bash
# AURALIS: tekis (papkasiz) repo fayllarini standart Android Studio loyihasiga yig'adi.
#   bash assemble.sh            -> ./build-project
#   bash assemble.sh /yo'l/dir  -> ko'rsatilgan papkaga
# Qoidalar:
#   *.kt                 -> app/src/main/java/<package yo'li>/        (package qatoridan)
#   test__X.kt           -> app/src/test/java/<package yo'li>/X.kt      (JVM unit testlar)
#   androidTest__X.kt    -> app/src/androidTest/java/<package yo'li>/X.kt (qurilma/emulator testlari)
#   res__<papka>__<fayl> -> app/src/main/res/<papka>/<fayl>
#   schema__<n>.json     -> app/schemas/uz.dinov.auralis.data.AuralisDatabase/<n>.json (Room sxemalari)
#   app.build.gradle.kts -> app/build.gradle.kts, app.lint.xml -> app/lint.xml
set -euo pipefail

SRC="$(cd "$(dirname "$0")" && pwd)"
OUT="${1:-$SRC/build-project}"
case "$OUT" in /*) ;; *) OUT="$SRC/$OUT" ;; esac

rm -rf "$OUT"
APP="$OUT/app"
MAIN="$APP/src/main"
mkdir -p "$MAIN/java" "$MAIN/res" "$APP/schemas/uz.dinov.auralis.data.AuralisDatabase"

cp "$SRC/settings.gradle.kts" "$SRC/build.gradle.kts" "$SRC/gradle.properties" "$OUT/"
cp "$SRC/app.build.gradle.kts" "$APP/build.gradle.kts"
cp "$SRC/proguard-rules.pro" "$APP/"
cp "$SRC/AndroidManifest.xml" "$MAIN/"
cp "$SRC/app.lint.xml" "$APP/lint.xml"
for doc in README.md CHANGELOG.md LIMITATIONS.md SIGNING.md PRIVACY.md OFL-Manrope.txt OFL-Unbounded.txt; do
  [ -f "$SRC/$doc" ] && cp "$SRC/$doc" "$OUT/" || true
done
mkdir -p "$OUT/branding"
cp "$SRC"/auralis_*.svg "$SRC"/auralis_*.png "$OUT/branding/" 2>/dev/null || true

kt=0; tests=0
for f in "$SRC"/*.kt; do
  name=$(basename "$f")
  pkg=$(grep -m1 '^package ' "$f" | awk '{print $2}' | tr '.' '/')
  case "$name" in
    test__*)        dest="$APP/src/test/java/$pkg";        file="${name#test__}"; tests=$((tests+1)) ;;
    androidTest__*) dest="$APP/src/androidTest/java/$pkg"; file="${name#androidTest__}"; tests=$((tests+1)) ;;
    *)              dest="$MAIN/java/$pkg";               file="$name"; kt=$((kt+1)) ;;
  esac
  mkdir -p "$dest"
  cp "$f" "$dest/$file"
done

rs=0
for f in "$SRC"/res__*; do
  name=$(basename "$f")
  rel="${name#res__}"
  dir="${rel%%__*}"
  file="${rel#*__}"
  mkdir -p "$MAIN/res/$dir"
  cp "$f" "$MAIN/res/$dir/$file"
  rs=$((rs+1))
done

for f in "$SRC"/schema__*.json; do
  [ -f "$f" ] || continue
  n=$(basename "$f"); n="${n#schema__}"
  cp "$f" "$APP/schemas/uz.dinov.auralis.data.AuralisDatabase/$n"
done

echo "AURALIS loyihasi tayyor: $OUT  (Kotlin: $kt, test: $tests, resurs: $rs)"
