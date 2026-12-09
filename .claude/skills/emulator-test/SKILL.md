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

## Every run
1. Boot headless (run in background, it keeps running):
   `~/Android/Sdk/emulator/emulator -avd launcher29 -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect`
2. Build: `mise x -- ./gradlew test assembleDebug`
3. Run: `scripts/emulator-test.sh` (optionally pass an APK path; screenshots go to `build/emulator-shots/`).
   It waits for boot, installs, sets the HOME activity, cold-starts via HOME, then checks:
   keyboard opens on HOME, first command after cold start isn't dropped, `ls`, `help`, unknown name error,
   `open sett` launches Settings, HOME returns and reopens the keyboard, bare prefix `cam` launches Camera,
   `clear`, restart after force-stop, and no crash lines in `logcat -b crash`.
4. Must print `ALL PASSED`. Run it 3 times for anything touching focus/keyboard (it was flaky there before).
5. Look at the screenshots (`Read` the PNGs) for layout problems: wrapped lines, overlap with the keyboard, status line.
6. New bug found → add a pure unit test in `app/src/test` if it's in `core/`, otherwise add a check to `scripts/emulator-test.sh`.

Stop the emulator afterwards: `~/Android/Sdk/platform-tools/adb emu kill`.
