#!/usr/bin/env bash
set -uo pipefail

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
system_keyboard_shown() { "$adb" shell dumpsys input_method | grep -q "mInputShown=true"; }
ui_dump() {
    "$adb" shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
    "$adb" shell cat /sdcard/ui.xml
}
ui_has() { ui_dump | grep -q "$1"; }
wait_for() {
    local _
    for _ in 1 2 3 4 5 6; do
        ui_has "$1" && return 0
        sleep 1
    done
    return 1
}
tap_node() {
    local center
    center="$(ui_dump | python3 -I -c '
import re, sys
attribute, value = sys.argv[1], sys.argv[2]
for node in re.findall(r"<node [^>]*>", sys.stdin.read()):
    match = re.search(attribute + r"=\"([^\"]*)\"", node)
    if match and match.group(1).lower() == value.lower():
        left, top, right, bottom = map(int, re.findall(r"\d+", re.search(r"bounds=\"([^\"]*)\"", node).group(1)))
        print((left + right) // 2, (top + bottom) // 2)
        break
' "$1" "$2")"
    [ -n "$center" ] || return 1
    "$adb" shell input tap $center
}
declare -A key_centers=()
load_keys() {
    local id x y
    while read -r id x y; do
        key_centers["$id"]="$x $y"
    done < <(ui_dump | python3 -I -c '
import re, sys
for node in re.findall(r"<node [^>]*>", sys.stdin.read()):
    match = re.search(r"resource-id=\"(key-[^\"]*)\"", node)
    if match:
        left, top, right, bottom = map(int, re.findall(r"\d+", re.search(r"bounds=\"([^\"]*)\"", node).group(1)))
        print(match.group(1), (left + right) // 2, (top + bottom) // 2)
')
}
tap_key() {
    [ "${#key_centers[@]}" -gt 0 ] || load_keys
    local center="${key_centers[$1]:-}"
    [ -n "$center" ] || { tap_node resource-id "$1"; return; }
    "$adb" shell input tap $center
}
declare -A digit_keys=([1]=q [2]=w [3]=e [4]=r [5]=t [6]=z [7]=u [8]=i [9]=o [0]=p)
hold_key() {
    [ "${#key_centers[@]}" -gt 0 ] || load_keys
    local x y
    read -r x y <<< "${key_centers[$1]}"
    "$adb" shell input swipe "$x" "$y" $((x + ${2:-0})) "$y" 900
}
tap_keys() {
    local word="$1" i char
    for ((i = 0; i < ${#word}; i++)); do
        char="${word:$i:1}"
        [ "$char" = " " ] && char="space"
        if [ -n "${digit_keys[$char]:-}" ]; then
            hold_key "key-${digit_keys[$char]}"
        else
            tap_key "key-$char"
        fi
    done
}
enter_on_screen() {
    tap_keys "$1"
    tap_key "key-enter"
    sleep 1.5
}
type_line() {
    "$adb" shell input text "$(printf '%s' "$1" | sed 's/ /%s/g')"
    "$adb" shell input keyevent KEYCODE_ENTER
    sleep 1.5
}
go_home() {
    "$adb" shell input keyevent KEYCODE_HOME
    sleep 1
    for _ in $(seq 1 20); do
        ui_has 'resource-id="key-enter"' && break
        sleep 0.5
    done
    sleep 1.5
}
wait_boot() {
    "$adb" wait-for-device
    for _ in $(seq 1 120); do
        [ "$("$adb" shell getprop sys.boot_completed | tr -d '\r')" = "1" ] && break
        sleep 2
    done
}
home_holder() {
    "$adb" shell cmd package resolve-activity -a android.intent.action.MAIN -c android.intent.category.HOME \
        | grep -m1 packageName | tr -d '\r '
}

wait_boot
"$adb" shell settings put global window_animation_scale 0
"$adb" shell settings put global transition_animation_scale 0

"$adb" uninstall "$package" > /dev/null 2>&1 || true
"$adb" install "$apk" > /dev/null
"$adb" logcat -c

"$adb" shell am start -n "$activity" > /dev/null
sleep 3
shot 01-popup
resumed | grep -q "permissioncontroller" && pass "popup asks to become default home on first start" || fail "no default-home popup on first start"
tap_node text "CANCEL" || "$adb" shell input keyevent KEYCODE_BACK
sleep 2
ui_has "not the default home app yet" && pass "declining the popup prints a hint" || fail "no hint after declining popup"

tap_keys "home"
tap_key "key-enter"
sleep 2
resumed | grep -q "permissioncontroller" && pass "home command reopens the popup" || fail "home command did not open popup"
tap_node text "Term Launcher" || true
sleep 1
tap_node text "Set as default" || tap_node text "SET AS DEFAULT" || true
sleep 2
shot 02-accepted
home_holder | grep -q "$package" && pass "accepting makes it the default home app" || fail "not default after accepting: $(home_holder)"
ui_has "term launcher is your home app" && pass "confirmation printed" || fail "no confirmation line"

go_home
resumed | grep -q "$package" && pass "HOME shows the launcher" || fail "HOME does not show the launcher"
system_keyboard_shown && fail "system keyboard is showing" || pass "system keyboard stays hidden"
ui_has 'resource-id="key-enter"' && pass "terminal keyboard is visible" || fail "terminal keyboard missing"
status_bar_hidden() { "$adb" shell dumpsys window | grep -q "mTopIsFullscreen=true"; }
status_bar_hidden && pass "status bar hidden on the home screen" || fail "status bar visible on home screen"
focused() { "$adb" shell dumpsys window | grep -m1 mCurrentFocus | grep -q "$package"; }
for shade in expand-notifications expand-settings; do
    "$adb" shell cmd statusbar "$shade"
    sleep 2
    focused && pass "$shade is closed again on the home screen" || fail "$shade stayed open"
done
read -r _ top_bar_top _ _ < <(ui_dump | grep -oE 'resource-id="status"[^>]*bounds="[^"]*"' | grep -oE '[0-9]+' | tr '\n' ' ')
[ "${top_bar_top:-0}" -ge 60 ] && pass "top bar starts below the status bar strip" || fail "top bar at y=$top_bar_top, inside the strip"

enter_on_screen "ls"
ui_has '(all hidden: ls -a shows them' && pass "all apps hidden by default" || fail "apps not hidden by default"
enter_on_screen "settings"
ui_has 'settings is hidden: open .settings' && pass "hidden app needs a dot" || fail "no dot hint for hidden app"
enter_on_screen "unhide *"
enter_on_screen "clear"

tap_keys "ls"
tap_key "key-enter"
sleep 1.5
shot 03-ls-on-screen-keys
ui_has "settings" && pass "on-screen keys type and run ls" || fail "on-screen keys did not run ls"

tap_keys "oepn"
tap_key "key-backspace"
tap_key "key-backspace"
tap_key "key-backspace"
tap_keys "pen set"
tap_key "key-tab"
sleep 1
ui_has 'text="open settings"' && pass "backspace + tab on screen keys -> open settings" || fail "backspace/tab on screen keys failed"
tap_key "key-enter"
sleep 2
resumed | grep -q "com.android.settings" && pass "enter launches Settings" || fail "enter did not launch Settings"
status_bar_hidden && fail "status bar hidden inside other apps" || pass "other apps keep their status bar"
"$adb" shell am kill "$package"
sleep 1
"$adb" shell input keyevent KEYCODE_BACK
go_home
resumed | grep -q "$package" && pass "closing an app with BACK returns to the launcher" || fail "BACK from app did not return to launcher"
ui_has 'text="~ \$ open settings"' && ui_has 'text="starting settings"' \
    && pass "history survives leaving and the launcher being killed" || fail "history lost after returning"

type_line "help"
type_line "nope"
shot 04-help-and-error
ui_has "not found: nope" && pass "hardware keys type commands" || fail "hardware key input failed"

type_line "clear"
ui_has 'resource-id="key-z"' && ui_has 'resource-id="key-y"' && ! ui_has 'resource-id="key-ü"' \
    && pass "keyboard is QWERTZ without umlaut keys" || fail "keyboard layout wrong"
option_slide=$((40 * $("$adb" shell wm density | grep -oE '[0-9]+' | tail -1) / 160 * 3 / 2))
hold_key key-a
hold_key key-o "$option_slide"
hold_key key-u "$option_slide"
hold_key key-s
sleep 1
ui_has 'text="äöüß"' && pass "long-press a/s and slide on o/u type ä/ö/ü/ß" || fail "long-press umlauts failed"
for _ in 1 2 3 4; do tap_key "key-backspace"; done
tap_keys "open 42"
ui_has 'text="open 42"' && pass "long-press on the top row types digits" || fail "digits via long-press failed"
hold_key key-backspace
sleep 1
ui_has 'text="open "' && pass "long-press backspace deletes a word" || fail "word delete failed"
hold_key key-backspace
ui_has 'resource-id="key-1"' && fail "number row still shown" || pass "number row is gone"
enter_on_screen "mkdir tools"
enter_on_screen "mv sett* c*r tools"
enter_on_screen "ls"
ui_has 'text="tools/  camera' && pass "mv with globs takes apps out of ~" || fail "ls after mv still shows moved apps"
enter_on_screen "ls tools"
ui_has 'text="calendar  settings"' && pass "ls <folder> filters by folder" || fail "ls tools wrong"
enter_on_screen "hide clo*"
enter_on_screen "clear"
enter_on_screen "ls"
ui_has 'clock' && fail "hidden app still in ls" || pass "hide removes app from ls"
enter_on_screen "ls -a"
ui_has '\.clock' && pass "ls -a shows hidden app as .clock" || fail "ls -a misses hidden app"
enter_on_screen "mv .clock tools"
enter_on_screen "ls -a tools"
ui_has 'text="calendar  \.clock  settings"' && pass "mv moves a hidden app into a folder" || fail "mv of hidden app failed"
enter_on_screen ".clock"
ui_has 'clock is in tools/: open tools/.clock' && pass "open only sees the current folder" || fail "open reached into another folder"
enter_on_screen "tools/.clock"
resumed | grep -qi "deskclock" && pass "open tools/.clock launches hidden app by path" || fail "tools/.clock did not launch"
go_home
enter_on_screen "clear"
tap_keys "open c"
tap_key "key-tab"
sleep 1
ui_has 'text="camera  contacts"' && ui_has 'text="open c"' && pass "tab lists options when ambiguous" || fail "tab ambiguity listing wrong"
tap_keys "o"
tap_key "key-tab"
sleep 1
ui_has 'text="open contacts"' && pass "tab completes once unique" || fail "tab did not complete contacts"
tap_key "key-backspace"
for _ in $(seq 1 12); do tap_key "key-backspace"; done
enter_on_screen "cd tools"
enter_on_screen "open sett"
resumed | grep -q "com.android.settings" && pass "open works inside a folder" || fail "open inside folder failed"
go_home
ui_has 'text="~/tools \$ "' && pass "cd changes the prompt" || fail "prompt did not change after cd"
enter_on_screen "ls ."
shot 04b-folders
ui_has 'text="calendar  settings"' && pass "ls . lists current folder (hidden excluded)" || fail "ls . wrong"
enter_on_screen "cd .."
"$adb" shell am force-stop "$package"
go_home
sleep 3
enter_on_screen "ls *"
wait_for 'tools/settings' && ui_has 'text="~ \$ ls \*"' && pass "folders survive restart, ls * shows paths" || fail "config lost after restart"
enter_on_screen "ls -a tools"
ui_has '\.clock' && pass "hidden apps survive restart" || fail "hidden lost after restart"
enter_on_screen "unhide clock"
enter_on_screen "mv clock ~"

type_line "clo"
sleep 1
resumed | grep -qi "deskclock" && pass "bare prefix launches Clock" || fail "bare prefix 'clo' did not launch clock"
"$adb" shell am force-stop com.android.deskclock
sleep 2
resumed | grep -q "$package" && pass "killed app falls back to the launcher" || fail "killed app did not fall back to launcher"

type_line "clear"
shot 05-cleared

enter_on_screen "pin clock settings"
ui_has 'resource-id="pin-clock"' && ui_has 'resource-id="pin-settings"' && pass "pin adds dock icons" || fail "dock icons missing"
tap_node resource-id "pin-clock"
sleep 2
resumed | grep -qi "deskclock" && pass "tapping a dock icon launches the app" || fail "dock icon did not launch"
go_home
enter_on_screen "unpin settings"
ui_has 'resource-id="pin-settings"' && fail "unpin left the icon" || pass "unpin removes the dock icon"

listener="$package/$package.android.NoticeListener"
"$adb" shell cmd notification disallow_listener "$listener" > /dev/null 2>&1
go_home
ui_has 'notifications off: type notifs' && pass "top bar hints at notification access" || fail "no access hint in top bar"
enter_on_screen "notifs"
resumed | grep -q "com.android.settings" && pass "notifs opens notification access settings" || fail "notifs did not open settings"
"$adb" shell cmd notification allow_listener "$listener"
go_home
"$adb" shell cmd notification post -t anna chat1 hello > /dev/null
sleep 2
ui_has 'text="\[1\] shell: anna - hello"' && pass "top bar shows the latest notification" || fail "notification not in top bar"
enter_on_screen "notifs"
ui_has 'text="shell: anna - hello"' && pass "notifs lists notifications" || fail "notifs did not list"

"$adb" shell cmd notification allow_dnd "$package"
"$adb" shell appops set "$package" WRITE_SETTINGS allow
go_home
read -r _ status_top _ status_bottom < <(ui_dump | grep -oE 'resource-id="status"[^>]*bounds="[^"]*"' | grep -oE '[0-9]+' | tr '\n' ' ')
"$adb" shell input swipe 540 $(((status_top + status_bottom) / 2)) 540 900 300
wait_for 'resource-id="control-panel"' && pass "swipe down on the top bar opens the control center" || fail "swipe did not open panel"
ui_has 'text="\[-\] torch"' && pass "missing hardware shows as [-]" || fail "torch not shown as n/a"
tap_node resource-id "ctl-dnd"
wait_for 'text="\[x\] dnd"' && pass "dnd toggles on from the panel" || fail "dnd did not toggle on"
tap_node resource-id "ctl-dnd"
wait_for 'text="\[ \] dnd"' && pass "dnd toggles off again" || fail "dnd did not toggle off"
enter_on_screen "vol 50"
ui_has 'text="vol: 53%"\|text="vol: 50%"\|text="vol: 47%"' && pass "vol sets media volume" || fail "vol did not set volume"
tap_node resource-id "ctl-vol-up"
wait_for 'text="vol: 6[0-9]%"' && pass "panel [+] raises volume" || fail "panel [+] did not raise volume"
enter_on_screen "bright 30"
brightness="$("$adb" shell settings get system screen_brightness | tr -d '\r')"
[ "$brightness" = "77" ] && pass "bright 30 sets brightness" || fail "brightness is $brightness, expected 77"
shot 07-control-center
tap_node resource-id "ctl-close"
sleep 1
ui_has 'resource-id="control-panel"' && fail "close left the panel open" || pass "close hides the control center"
enter_on_screen "ctl"
ui_has 'resource-id="control-panel"' && pass "ctl opens the control center" || fail "ctl did not open panel"
enter_on_screen "ctl"

aapt2="$(ls -d "${ANDROID_HOME:-$HOME/Android/Sdk}"/build-tools/*/aapt2 | tail -1)"
manifest="$("$aapt2" dump xmltree --file AndroidManifest.xml "$apk")"
if [[ "$manifest" == *FakePlayerActivity* ]]; then
    "$adb" shell am start -n "$package/.FakePlayerActivity" > /dev/null
    go_home
    ui_has 'text="♪ emulator band - test song"' && ui_has 'text="\[||\]"' \
        && pass "top bar shows what is playing" || fail "now playing missing"
    shot 06-top-bar
    read -r _ status_top _ status_bottom < <(ui_dump | grep -oE 'resource-id="status"[^>]*bounds="[^"]*"' | grep -oE '[0-9]+' | tr '\n' ' ')
    read -r toggle_left _ toggle_right _ < <(ui_dump | grep -oE 'resource-id="media-toggle"[^>]*bounds="[^"]*"' | grep -oE '[0-9]+' | tr '\n' ' ')
    "$adb" shell input tap $(((toggle_left + toggle_right) / 2)) $((status_bottom + (status_bottom - status_top) * 4 / 5))
    wait_for 'text="\[|>\]"' && pass "pause button pauses the player" || fail "media toggle did not pause"
else
    echo "SKIP  music checks (release APK has no fake player)"
fi

"$adb" shell am force-stop "$package"
go_home
resumed | grep -q "$package" && pass "launcher restarts after force-stop" || fail "launcher did not restart"
sleep 2
resumed | grep -q "permissioncontroller" && fail "popup shown although already default" || pass "no popup when already default"

crashes="$("$adb" logcat -d -b crash | grep -c "$package" || true)"
[ "$crashes" = "0" ] && pass "no crashes in logcat" || fail "$crashes crash lines in logcat"

if [ "${SKIP_REBOOT:-0}" != "1" ]; then
    "$adb" reboot
    wait_boot
    sleep 5
    go_home
    resumed | grep -q "$package" && pass "still the home app after reboot" || fail "not home after reboot"
fi

echo "screenshots: $shots"
[ "$failures" = "0" ] && echo "ALL PASSED" || { echo "$failures FAILED"; exit 1; }
