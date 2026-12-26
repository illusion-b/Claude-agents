#!/bin/bash
# Needs: apt-get install aapt apksigner zipalign dalvik-exchange libandroid-23-java, and a JDK.
# KEYSTORE: signing key, made on the first run. Keep it: updates install only with the same key.
set -euo pipefail
cd "$(dirname "$0")"
SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
KEYSTORE=${KEYSTORE:-$PWD/signing.keystore}
rm -rf build && mkdir -p build/gen build/classes build/test
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I "$SDK" -0 arsc -F build/raw.apk
javac -encoding UTF-8 -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath "$SDK" -d build/classes \
  $(find src build/gen -name '*.java')
javac -encoding UTF-8 -d build/test src/app/schoolwidget/Plan.java test/PlanTest.java
java -cp build/test app.schoolwidget.PlanTest
dalvik-exchange --dex --min-sdk-version=24 --output=build/classes.dex build/classes
(cd build && aapt add raw.apk classes.dex >/dev/null)
zipalign -f 4 build/raw.apk build/aligned.apk
[ -f "$KEYSTORE" ] || keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
  -alias app -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=School Widget"
apksigner sign --min-sdk-version 24 --ks "$KEYSTORE" --ks-pass pass:android --out build/school-widget.apk build/aligned.apk
apksigner verify --verbose --min-sdk-version 24 build/school-widget.apk | grep -E '^Verif'
