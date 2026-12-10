---
name: emulator-test
description: Test the launcher end-to-end in a headless API 29 Android emulator (install, set as HOME, type commands, screenshots, logcat crash check). Use before every commit/release of phone-launcher.
---

# Emulator test

Hard rule: every change is tested here before it ships.

## One-time setup
```bash
sdk=~/Android/Sdk
JAVA_HOME=$(mise where java) $sdk/cmdline-tools/latest/bin/sdkmanager --install "platform-tools" "system-images;android-29;default;x86_64" "platforms;android-37.2"
echo no | JAVA_HOME=$(mise where java) $sdk/cmdline-tools/latest/bin/avdmanager create avd -n launcher29 -k "system-images;android-29;default;x86_64" -d pixel_3 --force
```

## Rule (user, 2026-12-10)
Don't run the full script end-to-end anymore. Use it as a library of checks: boot the emulator (`-memory 1536`),
install the APK and run only the few adb steps that cover the changed feature. Note: uiautomator reports Compose
bounds in the top bar shifted up (it clipped `media-toggle` to y 95–152 while it's drawn at ~140–190), so tap
top-bar controls relative to the `status` line, not their reported centre.

## Every run (full script, only if the user asks)
1. Boot headless (run in background, it keeps running):
   `~/Android/Sdk/emulator/emulator -avd launcher29 -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect`
2. Build: `mise x -- ./gradlew test assembleDebug`
3. Run: `scripts/emulator-test.sh` (optionally pass an APK path; screenshots go to `build/emulator-shots/`).
   It reinstalls fresh, then checks: default-home popup on first start, CANCEL prints a hint, `home` reopens it,
   accepting makes it default + prints confirmation, system IME hidden, terminal keyboard typing (tap by resource-id
   `key-<char>`, `key-tab`, `key-backspace`, `key-enter`), hardware keys, Back/kill from an app returns to the launcher,
   all apps hidden by default (+ dot hint, `unhide *`), bash-like tab options, `mv .clock tools`, `.clock` launch,
   `open` inside a folder, QWERTZ/umlaut keys, folders (`mkdir`, `mv` with globs, `ls <folder>`, `cd`, `ls .`, `ls *`), `hide` + `ls -a`,
   config surviving a force-stop. Lines containing `*`, `.`, `/` must be typed with on-screen keys (`enter_on_screen`),
   because `adb shell input text` goes through the device shell, which would expand `*`. Prefix launch (`clo` → Clock; the emulator Camera crashes on its own, don't use it), restart after force-stop,
   `pin`/`unpin` dock icons (tap `pin-<name>`), notification access (revoked/granted with
   `cmd notification disallow_listener|allow_listener`, test notification via `cmd notification post`),
   and the now-playing line + `[||]` toggle. The music checks only run on the debug APK: they start the
   debug-only `.FakePlayerActivity` (a fake media session), because the emulator has no real player with one.
   Control center: grants dnd access (`cmd notification allow_dnd`) and WRITE_SETTINGS (`appops set`), opens the
   panel by swiping the top bar, toggles dnd, sets volume/brightness, checks `[-] torch` (emulator has no flash
   or bluetooth). If RAM is short, boot the emulator with `-memory 1536` and run `./gradlew --stop` first.
   Then no crashes, still home after reboot (`SKIP_REBOOT=1` to skip).
   A full run takes ~10 min: run it in the background with output to a log file (tool calls time out at 10 min).
   Key coordinates are cached once (`load_keys`); `go_home` waits for the keyboard plus 1.5 s, because a cold-started
   launcher shows its keys slightly before it accepts taps.
4. Must print `ALL PASSED`. Test debug and the signed release APK (R8). If a run fails broadly, a leftover system
   dialog from manual poking is the usual cause: press Back and rerun.
5. Look at the screenshots (`Read` the PNGs) for layout problems: wrapped lines, overlap with the keyboard, status line.
6. New bug found → add a pure unit test in `app/src/test` if it's in `core/`, otherwise add a check to `scripts/emulator-test.sh`.

Stop the emulator afterwards: `~/Android/Sdk/platform-tools/adb emu kill`.
