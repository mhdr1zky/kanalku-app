#!/usr/bin/env bash
# Membuat tiga APK untuk uji/uji_update.py: 1.1, 1.2, dan 1.3 dengan kunci tanda tangan yang sama.
# Alamat kabar dan rilisnya diarahkan ke server uji di komputer (10.0.2.2 dari emulator). Kode lain tidak diubah.
# Dikerjakan di salinan, jadi sumber aslinya tetap.
# Ditambah asli-1.0 dan asli-1.1, yang membaca GitHub sebenarnya, untuk "uji_update.py github".
set -e
cd "$(dirname "$0")/.."
T=build/update; rm -rf $T; mkdir -p $T
rm -rf build/salinan; mkdir -p build/salinan
git ls-files -z | xargs -0 cp --parents -t build/salinan
cd build/salinan
J=app/src/main/java/com/layaranak/tv
sed -i 's#https://raw.githubusercontent.com/triresal/kanalku-status/main/kabar.json#http://10.0.2.2:8123/kabar.json#; s#https://api.github.com/repos/triresal/kanalku-status/contents/kabar.json#http://10.0.2.2:8123/cadangan.json#; s#Pattern.compile("https://github\\\\.com/#Pattern.compile("(?:http://10\\\\.0\\\\.2\\\\.2:8123|https://github\\\\.com)/#; s#/triresal/kanalku-app/releases/download/v\[\\\\w.\]{1,12}/KanalKu-\[\\\\w.\]{1,12}\\\\.apk#/[\\\\w./-]+#' $J/Status.java
# Perangkat uji tidak boleh ikut terhitung sebagai perangkat aktif.
sed -i 's#https://github.com/triresal/kanalku-status/releases/#http://10.0.2.2:8123/hitung/#' $J/Hadir.java; grep -q '10.0.2.2:8123/hitung' $J/Hadir.java; ! grep -q 'https://github.com/triresal/kanalku-status' $J/Hadir.java
sed -i 's#<application #<application android:usesCleartextTraffic="true" #' app/src/main/AndroidManifest.xml
sed -i 's#web.setWebChromeClient(new WebChromeClient());#web.setWebChromeClient(new WebChromeClient()); WebView.setWebContentsDebuggingEnabled(true);#' $J/MainActivity.java
grep -q '10.0.2.2:8123/kabar.json' $J/Status.java; grep -q '(?:http://10' $J/Status.java; grep -q usesCleartextTraffic app/src/main/AndroidManifest.xml; grep -q setWebContentsDebuggingEnabled $J/MainActivity.java
grep -n 'Pattern APK' $J/Status.java
[ "$1" = periksa ] && exit 0
for v in 31:1.1 32:1.2 33:1.3; do
  sed -i "s/^VERSI_KODE=.*/VERSI_KODE=${v%%:*}/; s/^VERSI_NAMA=.*/VERSI_NAMA=${v##*:}/" gradle.properties
  bash gradlew -q assembleDebug
  cp app/build/outputs/apk/debug/app-debug.apk ../update/KanalKu-${v##*:}.apk
done

# 1.1 dan 1.0 apa adanya, hanya dibuka untuk DevTools dan tidak ikut dihitung sebagai perangkat aktif.
cd ../..
asli() { # nama, asal
  rm -rf build/asli; mkdir -p build/asli; git archive "$2" | tar -x -C build/asli; cd build/asli
  sed -i 's#web.setWebChromeClient(new WebChromeClient());#web.setWebChromeClient(new WebChromeClient()); WebView.setWebContentsDebuggingEnabled(true);#' $J/MainActivity.java
  if [ -f $J/Hadir.java ]; then sed -i 's#https://github.com/triresal/kanalku-status/releases/#http://10.0.2.2:8123/hitung/#' $J/Hadir.java; ! grep -q 'https://github.com/triresal' $J/Hadir.java; fi
  grep -q setWebContentsDebuggingEnabled $J/MainActivity.java
  bash gradlew -q assembleDebug; cp app/build/outputs/apk/debug/app-debug.apk "../update/asli-$1.apk"; cd ../..
}
asli 1.1 HEAD
asli 1.0 v1.0
ls -l build/update
