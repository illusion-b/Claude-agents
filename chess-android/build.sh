#!/bin/bash
# Собирает chess.apk без Gradle. Нужны: build-tools и platform из Android SDK, JDK 17+, собранный ../chess/chess.html
# BT=<build-tools> PF=<platforms/android-35> ./build.sh
set -euo pipefail
cd "$(dirname "$0")"
rm -rf out && mkdir -p out/{assets,gen,classes}
# В приложении нет доступа в интернет: внешний шрифт убираем
sed '/fonts.googleapis.com/d' ../chess/chess.html > out/assets/chess.html
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -I "$PF/android.jar" --manifest AndroidManifest.xml -A out/assets --java out/gen -o out/raw.apk out/res.zip
javac --release 11 -Xlint:-options -cp "$PF/android.jar" -d out/classes $(find java out/gen -name '*.java')
"$BT/d8" --release --min-api 26 --lib "$PF/android.jar" --output out $(find out/classes -name '*.class')
(cd out && zip -q raw.apk classes.dex)
"$BT/zipalign" -f 4 out/raw.apk out/aligned.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass floating -alias chess -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Floating Chess" 
"$BT/apksigner" sign --ks key.jks --ks-pass pass:floating --out chess.apk out/aligned.apk
"$BT/apksigner" verify --min-sdk-version 26 chess.apk && ls -la chess.apk
