#!/usr/bin/env bash
# Builds dist/RunWalk.apk without the Android SDK: everything comes from Maven Central.
#   android-all  - Android 14 framework classes to compile against (Robolectric's copy)
#   dalvik-dx    - turns Java bytecode into classes.dex
#   apksig       - signs the APK (v2 scheme)
# Needs: JDK 17+, python3, curl, zip.
set -euo pipefail
cd "$(dirname "$0")"

BUILD=build
TOOLS=${TOOLS_DIR:-$BUILD/tools}
KEYSTORE=${KEYSTORE:-keys/runwalk.p12}
KEYPASS=${KEYPASS:-runwalk}
mkdir -p "$TOOLS" dist

fetch() {
  [ -s "$TOOLS/$2" ] || curl -sSfL --retry 5 --retry-all-errors -o "$TOOLS/$2" "https://repo1.maven.org/maven2/$1"
}
fetch org/robolectric/android-all/14-robolectric-10818077/android-all-14-robolectric-10818077.jar android-all.jar
fetch com/jakewharton/android/repackaged/dalvik-dx/16.0.1/dalvik-dx-16.0.1.jar dx.jar
fetch com/android/tools/build/apksig/2.3.0/apksig-2.3.0.jar apksig.jar

rm -rf "$BUILD/classes" "$BUILD/test" "$BUILD/apk" "$BUILD/signer"
mkdir -p "$BUILD/classes" "$BUILD/test" "$BUILD/apk" "$BUILD/signer"

echo "== timing tests"
javac -encoding UTF-8 -d "$BUILD/test" src/com/runwalk/timer/IntervalEngine.java test/IntervalEngineTest.java
java -cp "$BUILD/test" IntervalEngineTest

echo "== compile"
javac -encoding UTF-8 --release 8 -Xlint:-options -cp "$TOOLS/android-all.jar" \
  -d "$BUILD/classes" $(find src -name '*.java')

echo "== dex"
java -cp "$TOOLS/dx.jar" com.android.dx.command.Main --dex --min-sdk-version=26 \
  --output="$BUILD/apk/classes.dex" "$BUILD/classes"

echo "== manifest"
python3 tools/axml.py AndroidManifest.xml "$BUILD/apk/AndroidManifest.xml"

echo "== package"
rm -f "$BUILD/unsigned.apk"
(cd "$BUILD/apk" && zip -q -X "../unsigned.apk" AndroidManifest.xml classes.dex)

echo "== sign"
if [ ! -f "$KEYSTORE" ]; then
  mkdir -p "$(dirname "$KEYSTORE")"
  keytool -genkeypair -keystore "$KEYSTORE" -storetype PKCS12 -storepass "$KEYPASS" \
    -alias runwalk -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Run Walk"
fi
javac -cp "$TOOLS/apksig.jar" -d "$BUILD/signer" tools/Sign.java
# apksig 2.3.0 touches JDK-internal X.509 classes when it loads.
java --add-exports java.base/sun.security.x509=ALL-UNNAMED --add-exports java.base/sun.security.pkcs=ALL-UNNAMED \
  --add-exports java.base/sun.security.util=ALL-UNNAMED \
  -cp "$TOOLS/apksig.jar:$BUILD/signer" Sign "$KEYSTORE" "$KEYPASS" runwalk "$BUILD/unsigned.apk" dist/RunWalk.apk

ls -l dist/RunWalk.apk
