#!/bin/bash
# Собирает windows.apk без Gradle. Нужны: build-tools и platform из Android SDK, JDK 17+
# BT=<build-tools> PF=<platforms/android-35> ./build.sh
set -euo pipefail
cd "$(dirname "$0")"
rm -rf out && mkdir -p out/{gen,classes}
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -I "$PF/android.jar" --manifest AndroidManifest.xml --java out/gen -o out/raw.apk out/res.zip
javac --release 11 -Xlint:-options -cp "$PF/android.jar" -d out/classes $(find java out/gen -name '*.java')
"$BT/d8" --release --min-api 26 --lib "$PF/android.jar" --output out $(find out/classes -name '*.class')
(cd out && zip -q raw.apk classes.dex)
"$BT/zipalign" -f 4 out/raw.apk out/aligned.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass floating -alias chess -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Floating Windows"
"$BT/apksigner" sign --ks key.jks --ks-pass pass:floating --out windows.apk out/aligned.apk
"$BT/apksigner" verify --min-sdk-version 26 windows.apk && ls -la windows.apk
