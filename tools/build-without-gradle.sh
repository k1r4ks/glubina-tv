#!/usr/bin/env bash
# Builds the APK with nothing but the Android SDK and a JDK (17 or newer), without Gradle and without internet access.
#   ANDROID_HOME=~/Android/Sdk tools/build-without-gradle.sh
# Optional: APP_ID, VERSION_CODE, VERSION_NAME, OUT, KEYSTORE + KEYSTORE_PASSWORD + KEY_ALIAS (otherwise a debug key is made).
set -euo pipefail
cd "$(dirname "$0")/.."
SDK=${ANDROID_HOME:?set ANDROID_HOME to the folder of the Android SDK}
# version 34 if it is installed, otherwise the newest one
pick() { if [ -d "$1$2" ]; then echo "$1$2"; else ls -d "$1"* | sort -V | tail -1; fi; }
TOOLS=${BUILD_TOOLS:-$(pick "$SDK/build-tools/" 34.0.0)}
JAR=${ANDROID_JAR:-$(pick "$SDK/platforms/android-" 34)/android.jar}
AAPT2=${AAPT2:-$TOOLS/aapt2}
APP_ID=${APP_ID:-tv.glubina.home}; VERSION_CODE=${VERSION_CODE:-1}; VERSION_NAME=${VERSION_NAME:-1.0.0}
MAIN=${MAIN:-app/src/main}; OUT=${OUT:-build/glubina-tv.apk}
W=$(mktemp -d); trap 'rm -rf "$W"' EXIT
mkdir -p "$W"/{gen,classes,dex} "$(dirname "$OUT")"

"$AAPT2" compile --dir "$MAIN/res" -o "$W/res.zip"
sed 's#<manifest xmlns:android="http://schemas.android.com/apk/res/android">#<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="tv.glubina.home">#' "$MAIN/AndroidManifest.xml" > "$W/AndroidManifest.xml"
"$AAPT2" link -o "$W/base.apk" -I "$JAR" --manifest "$W/AndroidManifest.xml" --rename-manifest-package "$APP_ID" --java "$W/gen" \
  --min-sdk-version 26 --target-sdk-version 29 --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  --auto-add-overlay -0 ogg -0 ttf -A "$MAIN/assets" "$W/res.zip"
find "$W/gen" "$MAIN/java" -name '*.java' > "$W/sources"
javac -encoding UTF-8 -Xlint:all,-options,-serial,-deprecation -parameters --release 8 -cp "$JAR" -d "$W/classes" @"$W/sources"
find "$W/classes" -name '*.class' > "$W/list"
java -cp "$TOOLS/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib "$JAR" --output "$W/dex" @"$W/list"
(cd "$W/dex" && zip -q "$W/base.apk" classes.dex)
if [ -x "$TOOLS/zipalign" ]; then "$TOOLS/zipalign" -f 4 "$W/base.apk" "$W/aligned.apk"; else python3 tools/align.py "$W/base.apk" "$W/aligned.apk"; fi
if [ -z "${KEYSTORE:-}" ]; then
  KEYSTORE=build/debug.keystore; KEYSTORE_PASSWORD=android; KEY_ALIAS=debug
  [ -f "$KEYSTORE" ] || { mkdir -p build; keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android -alias debug -keyalg RSA -keysize 2048 -validity 12000 -dname "CN=Glubina TV debug" >/dev/null 2>&1; }
fi
export KEYSTORE_PASSWORD
java -jar "$TOOLS/lib/apksigner.jar" sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" --ks-pass env:KEYSTORE_PASSWORD --min-sdk-version 26 --out "$OUT" "$W/aligned.apk"
java -jar "$TOOLS/lib/apksigner.jar" verify --min-sdk-version 26 "$OUT"
echo "Built $OUT ($(wc -c < "$OUT") bytes)"
