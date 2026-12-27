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
check "there is no text input" not has 'EditText'
"$adb" shell cmd statusbar expand-notifications
sleep 2
check "notification shade stays open" focus_is StatusBar
"$adb" shell cmd statusbar collapse
check "closing the shade returns to the launcher" focus_is "$package"
sleep 0.5

tap_bar open
check "open lists folders" wait_for 'resource-id="choice-tools/"'
shot 01-folders
tap_id choice-tools/
check "folder lists apps" wait_for 'resource-id="app-settings"'
shot 02-apps
back
check "back returns to the folders" wait_for 'resource-id="choice-tools/"'
tap_id choice-tools/
tap_id app-settings
check "third tap launches the app" in_front com.android.settings
home
check "a launch does not fill the dock" not has 'resource-id="pin-settings"'
check "menu is closed after a launch" not has 'resource-id="menu"'

tap_bar ctl
check "ctl opens the control center" wait_for 'resource-id="control-panel"'
shot 03-control-center
tap_id ctl-vol
check "control center changes the volume" wait_for 'text="vol: '
home
sleep 1
look
check "home closes the control center" not has 'resource-id="control-panel"'

hold_and_drop() {
    "$adb" shell input motionevent DOWN $1
    sleep 1
    "$adb" shell input motionevent MOVE 540 900
    local target
    look
    target="$(center resource-id "$2")"
    "$adb" shell input motionevent MOVE $target
    sleep 0.5
    "$adb" shell input motionevent UP $target
}
tap_bar open
tap_id choice-tools/
wait_for 'resource-id="app-contacts"'
hold_and_drop "$(center resource-id app-contacts)" drop-social/
check "dragging an app onto a folder moves it" wait_for 'text="~ $ mv contacts social/"'
tap_id undo
check "undo takes the move back" wait_for 'resource-id="app-contacts"'
hold_and_drop "$(center resource-id app-settings)" drop-dock/
check "dropping on dock/ pins the app" wait_for 'resource-id="pin-settings"'
tap_id pin-settings
check "dock launches with one tap" in_front com.android.settings
home
tap_bar mv
tap_id "choice-sort apps"
check "sort mode shows an app" wait_for 'resource-id="sort-card"'
tap_id drop-games/
check "sorting an app offers undo" wait_for 'resource-id="sort-undo"'
home

tap_bar mv
tap_id "choice-new dir"
tap_id "choice-tools/"
tap_id choice-games
tap_id "choice-move app"
tap_id "choice-tools/"
tap_id app-clock
tap_id menu-move
tap_id "choice-tools/games/"
check "mv puts an app into a new subfolder" wait_for 'text="~ $ mv clock tools/games/"'
"$adb" shell am force-stop "$package"
home
check "history survives a restart" wait_for 'text="~ $ mkdir tools/games/"'
sleep 2
tap_bar clear
sleep 1
look
check "clear empties the history" not has 'text="~ $ mkdir tools/games/"'
shot 04-idle

check "no crashes" test -z "$("$adb" logcat -d -b crash | grep "$package")"
echo "screenshots: $shots"
[ "$failures" = 0 ] && echo "ALL PASSED" || { echo "$failures FAILED"; exit 1; }
