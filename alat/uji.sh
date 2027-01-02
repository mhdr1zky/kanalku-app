set -eu
python3 alat/check.py
bash gradlew :app:assembleDebug
python3 alat/check.py app/build/outputs/apk/debug/app-debug.apk
