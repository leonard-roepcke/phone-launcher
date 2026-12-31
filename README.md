# Term Launcher

A minimal Android home screen that looks like a terminal. Everything works with buttons; the log above them shows what each tap did.

<img src="docs/screenshot.png" width="300" alt="Dragging an app onto a folder">

## Buttons

| Button | What it does |
|---|---|
| `open` | browse your folders and launch an app |
| `do` | actions of your [Moss](https://github.com/leonard-roepcke/moss) apps: new note, timer, alarm, learn, weather, focus. Only what is installed is shown |
| `mv` | organize: sort apps, undo, move apps, pin apps, create, move, rename and delete folders |
| `ctl` | control center: wifi, bluetooth, torch, dnd, hotspot, brightness, volume |
| `torch`, `wifi` | toggle the flashlight, open the wifi panel |
| `more` | everything else, see below |
| `clear` | clear the log |

Android's Back goes up one level, Home closes everything. Tapping a menu's button again closes it.

## Launching with three taps

1. Tap `open`: your folders appear.
2. Tap a folder: its subfolders and apps appear. A folder with more than eight apps shows the seven most launched ones, `more` shows the rest.
3. Tap an app.

The dock above the buttons launches with a single tap. It works like a folder you fill yourself: only the apps you put there appear (max 8), and they stay in their normal folder too. It shows up as `dock/` when you sort or drag an app.

## Drag and drop

Hold an app or a folder until it lifts, then drag it. All your folders appear as drop targets.

| Drag | Onto | Result |
|---|---|---|
| app | a folder | moves it there |
| app | `+ new` | creates a folder for it |
| app | the dock | pins it at that spot; dragging inside the dock reorders it |
| dock app | the area above the folders | unpins it |
| folder | another folder | moves it inside |
| folder | `rename`, `delete` | renames or deletes it (delete asks first) |

With several apps ticked in `move app`, dragging one takes them all. After every change an `undo` button appears next to the log for five seconds; `mv` → `undo` goes back further.

## Sorting all apps

Tap `sort n` in the top right of `open`, or `mv` → `sort apps`. It shows one app at a time: drag it onto a folder, tap a folder (`dock/` is one of them), or keep it where it is. Progress is saved, so you can stop and continue later. Newly installed apps show up there too.

`uninstall app` removes the shown app (Android asks first; for preinstalled apps it opens the app info, where you can disable them). `remove folders` lets you tap folders to delete them; their apps move up one level.

## Folders

Every category is a folder: `games`, `work`, `social`, `media`, `web`, `travel`, `news` and `tools` exist from the start, and you can rename, move or delete them like your own. Folders can contain subfolders (`media/music/`). Apps that are in no folder are in `main/`.

A new app goes into the folder that matches its Android category (or a guess from its package name), if that folder exists; otherwise it goes to `main/`. `open` skips empty folders.

| `mv` action | How |
|---|---|
| `sort apps` | go through every app once, see above |
| `undo` | take back the last change to folders, pins or sorting |
| `move app` | pick a folder, tick one or more apps, `move n apps to ...`, tap the target |
| `dock apps` | tick apps for the dock (max 8) |
| `new dir` | pick where, then tap a suggested name or spell one |
| `move dir` | pick a folder, then the folder it goes into (`~/` is the top level) |
| `rename dir` | pick a folder, spell the new name |
| `delete dir` | asks first; its apps and subfolders move up one level |

## More

| `more` action | What it does |
|---|---|
| `notifs` | list notifications (first time: opens the settings to allow notification access) |
| `call` | pick a contact by first letter (first time: asks for contacts and phone access; without phone access it opens the dialer) |
| `theme` | switch the colors |
| `usage`, `limit`, `block`, `focus`, `streak` | screen time, daily limits and focus sessions (need the Fallow app, signed with the same key) |
| `home` | make Term Launcher the default home app |

Themes: `moss-night` (default, the night colors of [website-style-library](https://github.com/leonard-roepcke/website-style-library)), `green`, `amber`, `tokyo-night`, `gruvbox`, `catppuccin-mocha`, `nord`, `solarized-light`. A theme colors the log, buttons, dock icons and the system bars.

App names are labels in lowercase with spaces replaced by `-` (`Google Maps` → `google-maps`). Apps with the same label get numbered: `clock`, `clock-2`. Folders, pins, theme and the log survive restarts.

## Install

1. On the phone, open the [latest release](../../releases/latest) and download `term-launcher-vX.Y.Z.apk`.
2. Open the file and allow installing from your browser when asked.
3. Open Term Launcher. It asks to become your default home app: pick **Term Launcher** and tap **Set as default**.
   Missed it? Tap `more`, then `home`, or on Huawei/EMUI go to Settings → Apps → Default apps → Launcher.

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

- `core/` pure Kotlin, no Android imports: folders, menus, commands and the state reducer. Unit-tested on the JVM.
- `android/` the edges: querying installed apps, launching intents, system switches.
- `ui/` and `MainActivity.kt` Jetpack Compose UI and the HOME activity.

## License

MIT. The UI font is [Outfit](licenses/Outfit-OFL.txt) (SIL Open Font License).
