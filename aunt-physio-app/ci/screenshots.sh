#!/usr/bin/env bash
# Runs inside the emulator job: installs the APK and captures each screen
# (demo_screen values: home, exercise:N, guided:N, feeling:N, alldone, family),
# in light, dark and at 1.3x font size (impeccable android.md verification pass).
set -u
APK="$1"; OUT="$2"; PKG=uk.family.physio
mkdir -p "$OUT"
adb install -r "$APK"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
shot() { # name screen done
  adb shell am force-stop $PKG
  timeout 60 adb shell am start -W -n $PKG/.MainActivity --es demo_screen "$2" --ei demo_done "$3" >/dev/null
  sleep "${4:-4}"
  adb exec-out screencap -p > "$OUT/$1.png"
}
run_set() { # suffix
  shot "1-home$1" home 3
  shot "2-exercise$1" "exercise:3" 3
  shot "3-guided$1" "guided:3" 3 30
  shot "4-feeling$1" "feeling:3" 4
  shot "5-alldone$1" alldone 7
  shot "6-family$1" family 3
}
adb shell cmd uimode night no
run_set ""
adb shell cmd uimode night yes
run_set "-dark"
adb shell cmd uimode night no
adb shell settings put system font_scale 1.3
run_set "-font130"
adb shell settings put system font_scale 1.0
# Reminder notification: fire the receiver directly.
adb shell am force-stop $PKG
timeout 60 adb shell am start -W -n $PKG/.MainActivity --es demo_screen home --ei demo_done 3 >/dev/null
sleep 2
adb shell am broadcast -n $PKG/.Reminders\$ReminderReceiver --ei slot 1 || true
sleep 2
timeout 20 adb shell cmd statusbar expand-notifications
sleep 3
adb exec-out screencap -p > "$OUT/7-reminder.png"
adb shell cmd statusbar collapse
# Did the reminder alarms get scheduled?
timeout 30 adb shell dumpsys alarm | grep -A3 "$PKG" | head -40 > "$OUT/alarms.txt" || true
# Is a Malayalam TTS voice available on this emulator image? (Logged only.)
timeout 30 adb logcat -d | grep -iE "tts|physio|AndroidRuntime" | tail -80 > "$OUT/logcat.txt" || true
ls -la "$OUT"
