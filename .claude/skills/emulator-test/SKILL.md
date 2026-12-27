---
name: emulator-test
description: Test the launcher end-to-end in a headless API 29 Android emulator (install, set as HOME, tap through the menus, screenshots, logcat crash check). Use before every commit/release of phone-launcher.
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
Don't run the full script end-to-end anymore. Use it as a library of checks: boot the emulator, install the APK and run
only the few adb steps that cover the changed feature.

## Full script (only if the user asks, or a change touches the whole UI)
1. Boot headless (run in background, it keeps running):
   `~/Android/Sdk/emulator/emulator -avd launcher29 -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 1536`
2. Build: `ANDROID_HOME=~/Android/Sdk mise x -- ./gradlew test assembleDebug --parallel --build-cache`
3. Run `scripts/emulator-test.sh [apk]`. It reinstalls fresh and covers the home popup, command bar, folders, app launch,
   dock, control center, system shade, moving apps into a new subfolder, restart and crashes. Screenshots go to `build/emulator-shots/`.
   Don't run it next to a Gradle build: the emulator gets so slow that taps on a cold-started launcher are lost.
4. Must print `ALL PASSED`, for the debug and the signed release APK (R8). Look at the screenshots for layout problems.
5. New bug found: add a unit test in `app/src/test` if it's in `core/`, otherwise a check in the script.

## Testing drag and drop
`input swipe` never triggers the long-press. Use `input motionevent DOWN x y`, wait 1 s, `MOVE` once by at least 60 px, dump the UI
to find the `drop-<folder>/` targets (they only exist while dragging), `MOVE` there, then `UP`. Always dump again before reading
coordinates: the dock appearing shifts the panel. The sort card needs no long-press.

Stop the emulator afterwards: `~/Android/Sdk/platform-tools/adb emu kill`.
