# Term Launcher

A minimal Android home screen that looks like a terminal. Tap `open`, a category and an app, or type a command.

<img src="docs/screenshot.png" width="300" alt="Term Launcher showing ls output">

## Launching with three taps

The bar at the bottom holds the common commands: `open`, `ctl`, `torch`, `wifi`, `clear`.

1. Tap `open`: the categories appear (`games`, `work`, `social`, `media`, `web`, `travel`, `news`, `tools`, `other`, plus your own folders).
2. Tap a category: its five most launched apps appear, `+ n more` shows the rest.
3. Tap an app.

Android's own app category decides where an app goes; if there is none, the package name is used as a guess. `mkdir` and `mv` override it: `mkdir games`, `mv chess games`. Hidden apps are listed after visible ones.

The dock above the prompt launches with a single tap. It shows your pinned apps, or the five most launched ones if nothing is pinned. Back goes up one level, Home closes everything.

Tap the prompt to type a command with the system keyboard.

## Commands

| Command | Effect |
|---|---|
| `ls` | list folders (`games/`) and apps in the current folder |
| `ls -a` | also show hidden apps (as `.name`, like dotfiles) |
| `ls -l` | one app per line with its package name (tells apart apps with the same name) |
| `ls <folder>` | filter: only the apps in that folder |
| `ls *`, `ls s*`, `ls ?ail` | every app matching the pattern, across all folders, with its path |
| `ls .` / `ls ~` | current folder / top level |
| `open <name>` | launch an app in the current folder by name or prefix (`open sp` → spotify); other folders need a path: `open music/spotify`, `open ~/camera` |
| `open .<name>` | launch a hidden app (hidden apps need the leading dot) |
| `o <name>` | short for `open <name>` |
| `<name>` | same as `open <name>` |
| `cd <folder>`, `cd ..` | enter a folder / go back; the prompt shows where you are (`~/games $`) |
| `mkdir <folder>` | create a folder (category) |
| `mv <app>... <folder>` | move apps into a folder, globs ok (`mv sp* music`); `mv <app> ~` moves it back out |
| `rmdir <folder>` | delete a folder; its apps move back to `~` |
| `hide <app>...` | hide apps from `ls` (globs ok); `unhide` shows them again |
| `pin <app>...` | add a small icon to the dock above the prompt (max 8, tap to launch); `unpin` removes it |
| `ctl` | terminal-style control center |
| `bt`, `torch`, `dnd` `[on\|off]` | toggle bluetooth, flashlight, do-not-disturb |
| `wifi` | open the system wifi panel (Android 10+ doesn't let apps switch wifi) |
| `hotspot` | open the hotspot/tethering settings (apps can't switch the hotspot); `ctl` shows whether it is on |
| `bright`, `vol` `<0-100\|+\|->` | screen brightness, media volume |
| `theme` | list color themes (`*` marks the current one); `theme <name>` switches instantly and is saved |
| `call <name>` | call a contact by name or prefix (`call anna`, `call müller`); `call 0151 123` calls a number. First time: asks for contacts and phone access; without phone access it opens the dialer with the number filled in |
| `notifs` | list notifications (first time: opens the settings to allow notification access) |
| `usage [app\|week]` | screen time today, of one app, or of the week (this and the next four rows need the Fallow app, signed with the same key) |
| `limit [app] [minutes\|off]` | list the daily limits, or show, set or remove one (`limit youtube 30`) |
| `block <app> <duration>` | block an app for a while (`block instagram 2h`) |
| `focus [name] [25m\|stop\|status]` | start, stop or check a focus session |
| `streak` | show your Fallow streak |
| `alias`, `alias name=command words` | list aliases / define one (`alias m=open spotify`, `alias lg=ls * \| grep`); the first word of every input is expanded, saved across restarts |
| `unalias <name>...` | remove aliases |
| `cmd \| grep [-v] <pattern>` | filter the output lines of `ls`, `help`, `notifs`, `alias` or a Fallow command (case-insensitive; `-v` drops matches; chainable): `ls \| grep sp`, `ls * \| grep -v google`, `help \| grep pin` |
| `home` | make Term Launcher the default home app (opens the system popup) |
| `help` | show the commands |
| `clear` | clear the screen |

**All apps start hidden**: you pick what shows up with `unhide <app>` (or `unhide *` for everything). Hidden apps are like dotfiles: `ls -a` shows them as `.name`, and you open or move them with the dot (`.camera`, `mv .camera tools`).

Names are app labels in lowercase with spaces replaced by `-` (`Google Maps` → `google-maps`). Apps with the same label get numbered: `clock`, `clock-2` (`ls -l` shows which package is which). If a prefix matches several apps, the alphabetically first wins. `open` only looks in the current folder (it tells you where an app is if it lives elsewhere); `mv`, `hide`, `unhide` and `ls` patterns work across all folders. Paths work everywhere: `open tools/settings`, `mv tools/settings ~`, `./name`.

The terminal remembers its history and current folder when you open an app and come back, even if Android killed the launcher in between. Android's status bar, notification shade and quick settings work as usual.

Themes: `moss-night` (default, the night colors of [website-style-library](https://github.com/leonard-roepcke/website-style-library)), `green`, `amber`, `tokyo-night`, `gruvbox`, `catppuccin-mocha`, `nord`, `solarized-light`. A theme colors the terminal, buttons, dock icons and the system bars.

Folders and hidden apps are saved across restarts.

On a hardware keyboard you can type right away: `tab` completes like in a shell (pressing it again lists the options), `↑` / `↓` walk through the last 100 commands, ctrl+backspace deletes a word.

## Install

1. On the phone, open the [latest release](../../releases/latest) and download `term-launcher-vX.Y.Z.apk`.
2. Open the file and allow installing from your browser when asked.
3. Open Term Launcher. It asks to become your default home app: pick **Term Launcher** and tap **Set as default**.
   Missed it? Type `home`, or on Huawei/EMUI go to Settings → Apps → Default apps → Launcher.

After that, closing any app (Back, Home, or the app stopping) lands you back in the terminal.

To go back, pick your old launcher in the same setting.

Requires Android 10 (API 29) or newer. Tested on an API 29 emulator; built for a Huawei P30 Pro.

## Build

Command line only, no Android Studio needed. Needs JDK 21 and the Android SDK (`platforms;android-37.2`).

```bash
./gradlew test assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

End-to-end test in a headless API 29 emulator: see `.claude/skills/emulator-test/SKILL.md` and `scripts/emulator-test.sh`.

Releases: pushing a tag `vX.Y.Z` makes GitHub Actions build a signed APK and attach it to a GitHub Release.

## Layout

- `core/` pure Kotlin, no Android imports: command parsing, app resolution, state reducer, menu and categories. Unit-tested on the JVM.
- `android/` the edges: querying installed apps, launching intents, system switches.
- `ui/` and `MainActivity.kt` Jetpack Compose UI and the HOME activity.

## License

MIT
