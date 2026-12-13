#!/usr/bin/env bash
# Builds PlantTracker.apk without Gradle, using Ubuntu's Android tools:
#   sudo apt-get install android-sdk-build-tools android-sdk-platform-23 dalvik-exchange
set -euo pipefail
cd "$(dirname "$0")"

ANDROID_JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
SRC=app/src/main
OUT=build
rm -rf "$OUT" && mkdir -p "$OUT/classes" "$OUT/res"

echo "1/6 Compiling resources"
aapt2 compile --dir "$SRC/res" -o "$OUT/res.zip"

echo "2/6 Linking resources + manifest"
# Android Studio takes the package name from app/build.gradle; here we add it to a copy of the manifest.
sed 's#<manifest #<manifest package="app.planttracker" #' "$SRC/AndroidManifest.xml" > "$OUT/AndroidManifest.xml"
aapt2 link -o "$OUT/base.apk" -I "$ANDROID_JAR" --manifest "$OUT/AndroidManifest.xml" \
    --java "$OUT/gen" --min-sdk-version 23 --target-sdk-version 34 \
    --version-code 1 --version-name 1.0 "$OUT/res.zip"

echo "3/6 Compiling Java"
javac -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath "$ANDROID_JAR" \
    -d "$OUT/classes" $(find "$SRC/java" "$OUT/gen" -name '*.java')

echo "4/6 Converting to Android bytecode (dex)"
dalvik-exchange --dex --min-sdk-version=23 --output="$OUT/classes.dex" "$OUT/classes"

echo "5/6 Packaging"
cp "$OUT/base.apk" "$OUT/unaligned.apk"
(cd "$OUT" && zip -q -j unaligned.apk classes.dex)
zipalign -f -p 4 "$OUT/unaligned.apk" "$OUT/aligned.apk"

echo "6/6 Signing"
KEYSTORE=keystore/plant-tracker.jks
if [ ! -f "$KEYSTORE" ]; then
    mkdir -p keystore
    keytool -genkeypair -keystore "$KEYSTORE" -alias plant -keyalg RSA -keysize 2048 \
        -validity 10000 -storepass planttracker -keypass planttracker \
        -dname "CN=Plant Tracker" >/dev/null 2>&1
fi
apksigner sign --v4-signing-enabled false --ks "$KEYSTORE" --ks-pass pass:planttracker --key-pass pass:planttracker \
    --out PlantTracker.apk "$OUT/aligned.apk"
apksigner verify --verbose PlantTracker.apk | head -4
rm -rf "$OUT"
echo "Done: $(pwd)/PlantTracker.apk"
