#!/usr/bin/env bash
set -euo pipefail

apk="${1:-app/build/outputs/apk/debug/app-debug.apk}"
shots="${SHOTS_DIR:-build/emulator-shots}"
package="io.github.leonardroepcke.launcher"
activity="$package/.MainActivity"
adb="${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb"
failures=0

mkdir -p "$shots"

pass() { echo "PASS  $1"; }
fail() { echo "FAIL  $1"; failures=$((failures + 1)); }
shot() { "$adb" exec-out screencap -p > "$shots/$1.png"; }
resumed() { "$adb" shell dumpsys activity activities | grep -m1 -E "mResumedActivity|ResumedActivity:" || true; }
keyboard_shown() { "$adb" shell dumpsys input_method | grep -q "mInputShown=true"; }
type_line() {
    "$adb" shell input text "$(printf '%s' "$1" | sed 's/ /%s/g')"
    "$adb" shell input keyevent KEYCODE_ENTER
    sleep 1.5
}
go_home() {
    "$adb" shell input keyevent KEYCODE_HOME
    sleep 2
}

"$adb" wait-for-device
for _ in $(seq 1 120); do
    [ "$("$adb" shell getprop sys.boot_completed | tr -d '\r')" = "1" ] && break
    sleep 2
done
"$adb" shell settings put global window_animation_scale 0
"$adb" shell settings put global transition_animation_scale 0

"$adb" uninstall "$package" > /dev/null 2>&1 || true
"$adb" install "$apk" > /dev/null
"$adb" shell cmd package set-home-activity "$activity" > /dev/null
"$adb" logcat -c
"$adb" shell am force-stop "$package"
go_home
for _ in $(seq 1 30); do
    keyboard_shown && break
    sleep 1
done
sleep 0.5
shot 01-home

resumed | grep -q "$package" && pass "launcher is the resumed home activity" || fail "launcher not resumed after HOME"
keyboard_shown && pass "keyboard opens on HOME" || fail "keyboard not shown on HOME"

type_line "ls"
shot 02-ls
"$adb" shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
"$adb" shell cat /sdcard/ui.xml | grep -q "settings" && pass "first command after cold start works (ls lists settings)" || fail "ls output missing after cold start"

type_line "help"
type_line "nope"
shot 03-help-and-error

type_line "open sett"
resumed | grep -q "com.android.settings" && pass "open sett launches Settings" || fail "open sett did not launch Settings"
shot 04-settings

go_home
resumed | grep -q "$package" && pass "HOME returns to launcher" || fail "HOME did not return to launcher"
keyboard_shown && pass "keyboard reopens on HOME" || fail "keyboard not shown after returning"

type_line "cam"
resumed | grep -qiE "camera|permissioncontroller" && pass "bare prefix launches Camera" || fail "bare prefix 'cam' did not launch camera"
go_home

"$adb" shell input text "open%sset"
"$adb" shell input keyevent KEYCODE_TAB
sleep 1
"$adb" shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
"$adb" shell cat /sdcard/ui.xml | grep -q 'text="open settings"' && pass "tab completes open set -> open settings" || fail "tab completion did not work"
shot 05-tab
"$adb" shell input keyevent KEYCODE_ENTER
sleep 1.5
go_home

type_line "clear"
shot 06-cleared


"$adb" shell am force-stop "$package"
go_home
resumed | grep -q "$package" && pass "launcher restarts after force-stop" || fail "launcher did not restart"

crashes="$("$adb" logcat -d -b crash | grep -c "$package" || true)"
[ "$crashes" = "0" ] && pass "no crashes in logcat" || fail "$crashes crash lines in logcat"

if [ "${SKIP_REBOOT:-0}" != "1" ]; then
    "$adb" reboot
    "$adb" wait-for-device
    for _ in $(seq 1 120); do
        [ "$("$adb" shell getprop sys.boot_completed | tr -d '\r')" = "1" ] && break
        sleep 2
    done
    sleep 5
    go_home
    resumed | grep -q "$package" && pass "still the home app after reboot" || fail "not home after reboot"
fi

echo "screenshots: $shots"
[ "$failures" = "0" ] && echo "ALL PASSED" || { echo "$failures FAILED"; exit 1; }
