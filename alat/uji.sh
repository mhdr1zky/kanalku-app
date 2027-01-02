set -eu
python3 alat/check.py
bash gradlew :app:assembleDebug
python3 alat/check.py app/build/outputs/apk/debug/app-debug.apk
"$(find "$ANDROID_HOME/build-tools" -name apksigner | sort -V | tail -1)" verify --verbose app/build/outputs/apk/debug/app-debug.apk
