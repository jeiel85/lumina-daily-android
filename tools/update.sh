#!/usr/bin/env bash
# 공개된 1.4.4 를 켰다가 그 위에 새 판을 덮어 설치한다. 사용: tools/update.sh <새 apk> <그림 폴더>
# 두 판의 서명이 같아야 덮어지므로, 받은 1.4.4 를 시험용 디버그 키로 다시 서명한다.
set -euo pipefail
APK=$1; OUT=$2; PKG=com.jeiel85.luminadaily; W=$(mktemp -d); mkdir -p "$OUT"
curl -fsSL -o "$W/old.apk" https://github.com/jeiel85/lumina-daily-android/releases/download/v1.4.4/app-release.apk
echo "2fca0b3eed5bc86ffacb5966f7dbc142070cd1c2c8590c148db6bd6a6fd8d1b8  $W/old.apk" | sha256sum -c
"$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)/apksigner" sign --ks android/app/debug.keystore --ks-pass pass:android --key-pass pass:android "$W/old.apk"
version(){ adb shell dumpsys package $PKG | grep -m1 -o 'versionName=[^ ]*' | tr -d '\r'; }
first(){ adb shell dumpsys package $PKG | grep -m1 -o 'firstInstallTime=.*' | tr -d '\r'; }
adb install "$W/old.apk"; [ "$(version)" = versionName=1.4.4 ]; BORN=$(first)
adb shell am start -W -n $PKG/.MainActivity; sleep 15; adb exec-out screencap -p > "$OUT/0-old.png"
adb shell pidof $PKG >/dev/null || { echo "::error::1.4.4 가 켜지지 않아 업데이트를 시험할 수 없다"; exit 1; }
sleep 1; adb logcat -c; adb install -r "$APK"
echo "$(version) / $(first)"; [ "$(version)" != versionName=1.4.4 ]; [ "$(first)" = "$BORN" ]
adb shell am start -W -n $PKG/.MainActivity; sleep 10; adb exec-out screencap -p > "$OUT/0-updated.png"
adb shell pidof $PKG >/dev/null || { echo "::error::업데이트한 뒤 앱이 꺼졌다"; adb logcat -d -b crash | tail -60; exit 1; }
if adb logcat -d -b crash | grep -A20 "$PKG"; then echo "::error::업데이트한 뒤 충돌 기록이 있다"; exit 1; fi
adb uninstall $PKG   # 시험용 에뮬레이터. 다음 점검은 새로 설치한 상태에서 시작한다
echo "업데이트 문제 없음"
