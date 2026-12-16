# Term Launcher

A minimal Android home screen that looks like a terminal. Type a command, launch an app.

<img src="docs/screenshot.png" width="300" alt="Term Launcher showing ls output">

```
 14:32  Tue 08.12.2026  bat 78%
────────────────────────────────
$ ls
camera  firefox  signal  spotify ...
$ open sig       ([tab] → open signal)
```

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
| `ctl` | terminal-style control center (also: swipe down on the top bar) |
| `bt`, `torch`, `dnd` `[on\|off]` | toggle bluetooth, flashlight, do-not-disturb |
| `wifi` | open the system wifi panel (Android 10+ doesn't let apps switch wifi) |
| `hotspot` | open the hotspot/tethering settings (apps can't switch the hotspot); `ctl` shows whether it is on |
| `bright`, `vol` `<0-100\|+\|->` | screen brightness, media volume |
| `theme` | list color themes (`*` marks the current one); `theme <name>` switches instantly and is saved |
| `call <name>` | call a contact by name or prefix (`call anna`, `call müller`); `call 0151 123` calls a number. First time: asks for contacts and phone access; without phone access it opens the dialer with the number filled in |
| `notifs` | list notifications (first time: opens the settings to allow notification access) |
| `alias`, `alias name=command words` | list aliases / define one (`alias m=open spotify`, `alias lg=ls * \| grep`); the first word of every input is expanded, saved across restarts |
| `unalias <name>...` | remove aliases |
| `cmd \| grep [-v] <pattern>` | filter the output lines of `ls`, `help`, `notifs` or `alias` (case-insensitive; `-v` drops matches; chainable): `ls \| grep sp`, `ls * \| grep -v google`, `help \| grep pin` |
| `home` | make Term Launcher the default home app (opens the system popup) |
| `help` | show the commands |
| `clear` | clear the screen |

**All apps start hidden**: you pick what shows up with `unhide <app>` (or `unhide *` for everything). Hidden apps are like dotfiles: `ls -a` shows them as `.name`, and you open or move them with the dot (`.camera`, `mv .camera tools`).

Names are app labels in lowercase with spaces replaced by `-` (`Google Maps` → `google-maps`). Apps with the same label get numbered: `clock`, `clock-2` (`ls -l` shows which package is which). If a prefix matches several apps, the alphabetically first wins. `open` only looks in the current folder (it tells you where an app is if it lives elsewhere); `mv`, `hide`, `unhide` and `ls` patterns work across all folders. Paths work everywhere: `open tools/settings`, `mv tools/settings ~`, `./name`.

The terminal remembers its history and current folder when you open an app and come back, even if Android killed the launcher in between. The phone's status bar is hidden on the home screen (the terminal has its own); Android's pull-down shade (notifications, quick settings) is closed again immediately while the terminal is open; use the terminal's own top bar and `ctl` instead.

The terminal's own top bar shows the time, date and battery, then what is playing (`♪ artist - title` with `[|<] [||] [>|]` controls) and the latest notification (`[3] signal: anna - hi`, tap to open it). Music and notifications need notification access, which `notifs` asks for.

Themes: `green` (default), `amber`, `tokyo-night`, `gruvbox`, `catppuccin-mocha`, `nord`, `solarized-light`. A theme colors the terminal, keyboard, dock icons and the system navigation bar; `theme <tab>` completes the names.

`tab` works like in a shell: one match completes it, several matches complete up to where they differ, and pressing tab again lists the options. Folders and hidden apps are saved across restarts.

The launcher has its own minimal German (QWERTZ) terminal keyboard with a symbol row `- . * / ~` and no number row: long-press the top row for digits (`q`→1 … `p`→0), `a`→ä, `s`→ß, `/`→`|`, `-`→`=`; on `u` and `o` long-press gives the digit, slide right for ü/ö. Long-press backspace deletes the last word. `↑` / `↓` (bottom row, or the arrow keys on a hardware keyboard) walk through previously submitted commands like in bash; `↓` past the newest returns to the line you were typing. The last 100 commands are kept across restarts. The system keyboard never pops up. Hardware keyboards work too.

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

- `core/` pure Kotlin, no Android imports: command parsing, app resolution, state reducer, status line. Unit-tested on the JVM.
- `android/` the edges: querying installed apps, launching intents, reading the battery.
- `ui/` and `MainActivity.kt` Jetpack Compose UI and the HOME activity.

## License

MIT
