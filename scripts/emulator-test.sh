#!/usr/bin/env bash
set -uo pipefail

apk="${1:-app/build/outputs/apk/debug/app-debug.apk}"
shots="${SHOTS_DIR:-build/emulator-shots}"
package="io.github.leonardroepcke.launcher"
adb="${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb"
failures=0
screen=""

mkdir -p "$shots"

check() {
    local name="$1"
    shift
    if "$@"; then echo "PASS  $name"; else echo "FAIL  $name"; failures=$((failures + 1)); fi
}
not() { ! "$@"; }
shot() { "$adb" exec-out screencap -p > "$shots/$1.png"; }
look() {
    "$adb" shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    screen="$("$adb" shell cat /sdcard/ui.xml)"
}
has() { grep -q -- "$1" <<< "$screen"; }
wait_for() {
    for _ in $(seq 1 4); do
        look
        has "$1" && return 0
    done
    return 1
}
center() {
    has "$1=\"$2\"" || wait_for "$1=\"$2\"" || return 1
    python3 -I -c '
import re, sys
for node in re.findall(r"<node [^>]*>", sys.stdin.read()):
    if f"{sys.argv[1]}=\"{sys.argv[2]}\"" in node:
        left, top, right, bottom = map(int, re.findall(r"\d+", re.search(r"bounds=\"([^\"]*)\"", node).group(1)))
        print((left + right) // 2, (top + bottom) // 2)
        break
' "$1" "$2" <<< "$screen"
}
tap() {
    local point
    point="$(center "$1" "$2")"
    [ -n "$point" ] || return 1
    "$adb" shell input tap $point
}
tap_id() { tap resource-id "$1"; }
declare -A bar=()
tap_bar() {
    if [ -z "${bar[$1]:-}" ]; then
        bar[$1]="$(center resource-id "cmd-$1")"
    fi
    "$adb" shell input tap ${bar[$1]}
}
type_line() {
    "$adb" shell input text "${1// /%s}"
    "$adb" shell input keyevent KEYCODE_ENTER
}
home() { "$adb" shell input keyevent KEYCODE_HOME; }
back() { "$adb" shell input keyevent KEYCODE_BACK; }
in_front() {
    for _ in $(seq 1 10); do
        "$adb" shell dumpsys activity activities | grep -m1 ResumedActivity | grep -q "$1" && return 0
        sleep 0.3
    done
    return 1
}
focus_is() {
    for _ in $(seq 1 10); do
        "$adb" shell dumpsys window | grep -m1 mCurrentFocus | grep -q "$1" && return 0
        sleep 0.3
    done
    return 1
}
keyboard_shown() { "$adb" shell dumpsys input_method | grep -q "mInputShown=true"; }

"$adb" uninstall "$package" > /dev/null 2>&1
"$adb" install "$apk" > /dev/null || exit 1
"$adb" logcat -c
"$adb" shell am start -n "$package/.MainActivity" > /dev/null
check "first start asks to become the home app" in_front permissioncontroller
back
check "declining prints a hint" wait_for "not the default home app yet"
"$adb" shell cmd package set-home-activity "$package/.MainActivity" > /dev/null
home

check "command bar is shown" wait_for 'resource-id="cmd-open"'
check "own keyboard and top bar are gone" not has 'resource-id="\(key-enter\|top-bar\)"'
check "system keyboard stays hidden" not keyboard_shown
"$adb" shell cmd statusbar expand-notifications
sleep 2
check "notification shade stays open" focus_is StatusBar
"$adb" shell cmd statusbar collapse
check "closing the shade returns to the launcher" focus_is "$package"
sleep 0.5

tap_bar open
check "open lists categories" wait_for 'resource-id="cat-tools"'
shot 01-categories
tap_id cat-tools
check "category lists apps" wait_for 'resource-id="app-settings"'
shot 02-apps
back
check "back returns to the categories" wait_for 'resource-id="cat-tools"'
tap_id cat-tools
tap_id app-settings
check "third tap launches the app" in_front com.android.settings
home
check "launched app appears in the dock" wait_for 'resource-id="pin-settings"'
check "menu is closed after a launch" not has 'resource-id="app-list"'
tap_id pin-settings
check "dock launches with one tap" in_front com.android.settings
home

tap_bar ctl
check "ctl opens the control center" wait_for 'resource-id="control-panel"'
shot 03-control-center
tap_id ctl-vol-up
check "control center changes the volume" wait_for 'text="vol: '
home
sleep 1
look
check "home closes the control center" not has 'resource-id="control-panel"'

tap_id input
sleep 1
check "tapping the prompt opens the system keyboard" keyboard_shown
back
type_line "mkdir uni"
type_line "mv clock uni"
tap_bar open
check "own folder becomes a category" wait_for 'resource-id="cat-uni"'
back
"$adb" shell am force-stop "$package"
home
check "history survives a restart" wait_for 'text="created uni/"'
sleep 2
tap_bar clear
sleep 1
look
check "clear empties the history" not has 'text="created uni/"'
shot 04-idle

check "no crashes" test -z "$("$adb" logcat -d -b crash | grep "$package")"
echo "screenshots: $shots"
[ "$failures" = 0 ] && echo "ALL PASSED" || { echo "$failures FAILED"; exit 1; }
