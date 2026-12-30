#!/usr/bin/env bash
# On-device checks over adb. Create at least one alarm in the app first.
# Output goes to phone-output/, which git ignores. Never commit it.
#
#   scripts/phone-test.sh install app.apk   install or update, keeping data
#   scripts/phone-test.sh list              alarms, pending rings, system alarm slots
#   scripts/phone-test.sh ring [seconds]    ring the first alarm soon
#   scripts/phone-test.sh locked            ring with the screen off
#   scripts/phone-test.sh idle              ring while forced into idle (Doze)
#   scripts/phone-test.sh reboot            check alarms are restored after a restart
#   scripts/phone-test.sh timezone          check rescheduling after a time-zone change
#   scripts/phone-test.sh log               follow the app's log
set -euo pipefail
cd "$(dirname "$0")/.."

PKG=com.talkingalarm.app
OUT=phone-output
mkdir -p "$OUT"

hook() { adb shell am broadcast -n "$PKG/.DebugReceiver" "$@" >/dev/null; }
slots() { adb shell dumpsys alarm | grep -c "talkingalarm\|$PKG/.AlarmReceiver" || true; }
logs() { adb logcat -d -s TalkingAlarm:* AndroidRuntime:E; }
expect() { # pattern, description
    if logs | grep -qE "$1"; then echo "PASS  $2"; else echo "FAIL  $2"; return 1; fi
}

ring() { # seconds
    adb logcat -c
    hook --es cmd ring --ei seconds "$1"
    sleep $(($1 + 8))
    logs >"$OUT/ring.log"
    expect "fired SNOOZE" "alarm fired"
}

case "${1:-}" in
install)
    adb install -r -d "${2:?path to apk}"
    ;;
list)
    adb logcat -c
    hook --es cmd list
    sleep 2
    logs
    echo "system alarm lines mentioning the app: $(slots)"
    ;;
ring)
    ring "${2:-20}"
    expect "say: " "a sentence was spoken (talking alarms only)" || true
    ;;
locked)
    adb shell input keyevent KEYCODE_SLEEP
    ring 20
    echo "CHECK by eye: the ringing screen is over the lock screen."
    ;;
idle)
    trap 'adb shell dumpsys deviceidle unforce >/dev/null; adb shell dumpsys battery reset' EXIT
    adb shell dumpsys battery unplug
    adb shell input keyevent KEYCODE_SLEEP
    adb shell dumpsys deviceidle force-idle
    ring 60
    ;;
reboot)
    echo "before: $(slots) alarm lines"
    adb reboot
    adb wait-for-device
    until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 3; done
    sleep 20
    echo "after: $(slots) alarm lines"
    expect "reschedule after .*BOOT_COMPLETED" "rescheduled after reboot"
    ;;
timezone)
    old=$(adb shell getprop persist.sys.timezone | tr -d '\r')
    trap 'adb shell cmd alarm set-timezone "$old"' EXIT
    adb logcat -c
    adb shell cmd alarm set-timezone Asia/Tokyo
    sleep 5
    expect "reschedule after .*TIMEZONE_CHANGED" "rescheduled after time-zone change"
    ;;
log)
    adb logcat -s TalkingAlarm:* AndroidRuntime:E
    ;;
*)
    sed -n '2,14p' "$0"
    exit 1
    ;;
esac
