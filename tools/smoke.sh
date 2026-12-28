#!/usr/bin/env bash
# 에뮬레이터에서 앱을 실제로 켜고 눌러 본다. 사용: tools/smoke.sh <apk> <그림 폴더>
set -euo pipefail
APK=$1; OUT=$2; PKG=com.jeiel85.luminadaily; mkdir -p "$OUT"
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; }
alive(){ adb shell pidof $PKG >/dev/null || { echo "::error::$1 뒤에 앱이 꺼졌다"; adb logcat -d -b crash | tail -60; exit 1; }; }
# 화면에 있는 글자나 설명을 찾아 누른다
tap(){ local xy=""; for _ in 1 2 3 4 5 6; do
    adb shell uiautomator dump /sdcard/w.xml >/dev/null 2>&1 || true
    xy=$(adb exec-out cat /sdcard/w.xml | python3 -c "
import re,sys
for n in re.findall(r'<node [^>]*>',sys.stdin.read()):
    if 'text=\"$1\"' in n or 'content-desc=\"$1\"' in n:
        a=list(map(int,re.findall(r'\d+',re.search(r'bounds=\"([^\"]+)\"',n)[1])));print((a[0]+a[2])//2,(a[1]+a[3])//2);break")
    [ -n "$xy" ] && break; sleep 2; done
  [ -n "$xy" ] || { echo "::error::'$1' 이 화면에 없다"; shot "missing"; exit 1; }
  adb shell input tap $xy; sleep 3; }
# 키보드나 창이 몇 겹이든 오늘 장이 보일 때까지만 뒤로 간다
home(){ for _ in 1 2 3 4 5 6; do
    adb shell uiautomator dump /sdcard/w.xml >/dev/null 2>&1 || true
    if adb exec-out cat /sdcard/w.xml | grep '"Send"' >/dev/null; then return 0; fi
    adb shell input keyevent BACK; sleep 2; done; }
adb install -r "$APK"; adb logcat -c
adb shell am start -W -n $PKG/.MainActivity; sleep 2; shot 1-opening; sleep 8; shot 2-page; alive "첫 화면"
adb shell input swipe 300 700 850 1300 1200 & sleep 0.9; shot 3-dragging; wait; sleep 2; alive "빛 끌기"
tap Note; shot 4-note; adb shell input keyevent BACK; sleep 1; alive "해설"
tap Keep; shot 5-kept
tap "Past pages"; shot 6-shelf; tap Settings; shot 7-settings; alive "설정"
tap "Daily reminder"; shot 8-reminder; home
tap Send; sleep 4; shot 9-send; alive "보내기"
adb logcat -d | grep -E "그림을 찍지 못해|(paper|grain) (shader|program)" && { echo "::error::GL 로 찍지 못했다"; exit 1; } || true
adb logcat -d -b crash | grep -A20 "$PKG" && exit 1 || echo "문제 없음"
