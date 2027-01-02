#!/bin/bash
# Membuat build/KanalKu.apk tanpa Gradle. Butuh: aapt, dalvik-exchange, zipalign, apksigner, JDK, android.jar API 34.
# Kunci tanda tangan dibaca dari keystore.properties.
set -euo pipefail
cd "$(dirname "$0")/.."
J=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-34/android.jar}
nilai() { grep "^$2=" "$1" | cut -d= -f2-; }
[ -f keystore.properties ] || { echo 'keystore.properties belum ada. Lihat keystore.properties.contoh.'; exit 1; }
KODE=$(nilai gradle.properties VERSI_KODE); NAMA=$(nilai gradle.properties VERSI_NAMA)
M=app/src/main; B=build/apk
rm -rf $B; mkdir -p $B/kelas
sed "s|<manifest |<manifest package=\"com.layaranak.tv\" android:versionCode=\"$KODE\" android:versionName=\"$NAMA\" |" $M/AndroidManifest.xml | sed 's/${applicationId}/com.layaranak.tv/g; s|${labelKanalKu}|@string/app_name|g' > $B/AndroidManifest.xml
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$J" -d $B/kelas $(find $M/java -name '*.java') 2>&1 | grep -vi 'warning\|JAVA_' || true
dalvik-exchange --dex --min-sdk-version=21 --output=$B/classes.dex $B/kelas
aapt package -f --min-sdk-version 21 --target-sdk-version 34 -M $B/AndroidManifest.xml -S $M/res -A $M/assets -I "$J" -F $B/u.apk
(cd $B && aapt add u.apk classes.dex >/dev/null && zipalign -f 4 u.apk a.apk)
KS_PASS=$(nilai keystore.properties storePassword) KEY_PASS=$(nilai keystore.properties keyPassword) \
  apksigner sign --ks "$(nilai keystore.properties storeFile)" --ks-key-alias "$(nilai keystore.properties keyAlias)" \
  --ks-pass env:KS_PASS --key-pass env:KEY_PASS --out build/KanalKu.apk $B/a.apk
apksigner verify --verbose build/KanalKu.apk 2>/dev/null | grep '^Verifies'
echo "build/KanalKu.apk versi $NAMA ($KODE), daftar video: $([ -s $M/assets/kunci-api.txt ] && echo aktif || echo kosong karena tanpa kunci API)"
