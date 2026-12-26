#!/usr/bin/env bash
# Opens the app on a test phone and uses it the way a tester would.
P=org.lauralearning.practice
mkdir -p shots
words() { echo "On screen: $(grep -oE '(text|content-desc)="[^"]+"' <<<"$X" | sort -u | head -30 | tr '\n' ' ')"; }
fail() { words; echo "Network: $(adb shell ping -c1 -W3 8.8.8.8 2>&1 | tail -2 | tr '\n' ' ')"; adb exec-out screencap -p > shots/failed.png; echo "== crash"; adb logcat -b crash -d | tail -40; echo "== life"; adb logcat -d | grep -E "am_kill|am_crash|am_proc_died|ActivityManager: (Killing|Process|Force)|wm_finish|WindowManager: Force|ActivityTaskManager: .*(practice|Config)|cr_|Fatal signal|has died" | tail -40; adb logcat -b events -d | grep practice | tail -25; echo "== end"; echo "::error::$1"; exit 1; }
# Waits until the text is on the screen; leaves its bounds in $B.
see() {
  for _ in $(seq 1 25); do
    adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1
    X=$(adb shell cat /sdcard/u.xml 2>/dev/null)
    B=$(grep -oE "<node[^>]*\"[^\"]*$1[^\"]*\"[^>]*>" <<<"$X" | grep -oE 'bounds="[^"]*"' | tail -1 | grep -oE '[0-9]+' | tr '\n' ' ')
    [ -n "$B" ] && return 0
    sleep 2
  done
  fail "Did not see: $1"
}
tap() { see "$1"; read -r a b c d <<<"$B"; adb shell input tap $(((a+c)/2)) $(((b+d)/2)); sleep 2; }
pic() { adb exec-out screencap -p > "shots/$1.png"; }

adb install -r android-app/app/build/outputs/apk/debug/app-debug.apk || fail "Did not install"
adb shell am start -W -n $P/.MainActivity
see "Start practicing"; pic 1_start
tap "Start practicing"
see "What do you want to practice"; pic 2_choose
tap "Start practice"
see "Question 1 of 10"; pic 3_question
adb shell input keyevent 4
see "What do you want to practice"; echo "Back leaves a set"
adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity
see "What do you want to practice"; echo "Reopens where they left off"
for n in 1 2 3 4 5; do
  adb shell svc wifi disable; adb shell svc data disable; sleep 4
  adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity
  see "needs the internet"; [ $n = 1 ] && pic 4_offline
  tap "Try again"; see "needs the internet"
  adb shell svc wifi enable; adb shell svc data enable
  see "What do you want to practice"; echo "Recovers after being offline ($n)"
done
adb shell dumpsys activity activities | grep -q "topResumedActivity.*$P" || fail "The app is not in front"
echo "::notice::The app opened inside itself, practiced, went back, and recovered from being offline."
