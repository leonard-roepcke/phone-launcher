# Plan: Terminal-style launcher for the Huawei P30 Pro

## Context
This is a public GitHub project: an Android home-screen launcher for a Huawei P30 Pro (EMUI 10 or 12, Android 10, API 29). The home screen looks like a terminal: you type commands and they launch apps.
- **Stack:** Kotlin + Jetpack Compose.
- **Workflow:** command line only (Gradle + adb from the terminal/LazyVim, no Android Studio).
- **v1 scope:** list and launch apps, plus clock, date and battery in a status line.

## Look (v1)
```
 14:32  Tue 08.12.2026  bat 78%
────────────────────────────────
$ ls
firefox  signal  spotify  camera ...
$ open sig▌          (tab → signal)
```
- Black background, monospace font, a scrolling output history, and an input line at the bottom.
- The keyboard opens automatically when you press Home.

## Commands (v1)
| Command | Effect |
|---|---|
| `ls` | list the installed apps |
| `open <name>` / `<name>` | launch an app by exact name or unique prefix |
| `help` | show the commands |
| `clear` | clear the history |

## Architecture: pure core, effects at the edge
- `core/Command.kt`: `parse(input: String): Command`. A pure sealed class: `Ls`, `Open(query)`, `Help`, `Clear`, `Unknown`.
- `core/Resolve.kt`: `resolveApp(query, apps): Resolution` (`Found` or `NotFound`; with several prefix matches it picks the alphabetically first). Pure.
- `core/State.kt`: `reduce(state, event): State`. A pure reducer that holds the history and input.
- `android/AppRepository.kt`: the one place that queries the system for apps. It uses `PackageManager` with the `ACTION_MAIN` + `CATEGORY_LAUNCHER` intent.
- `android/Effects.kt`: launches intents and reads the battery from the sticky `ACTION_BATTERY_CHANGED` broadcast.
- `MainActivity.kt`: Compose UI. Declared in `AndroidManifest.xml` with the `HOME` + `DEFAULT` intent categories, `launchMode=singleTask`, and a `<queries>` entry for launcher intents.

The `core/` package has no Android imports, so it can be tested with plain JVM unit tests.

## Repo setup
- `minSdk 29`, `targetSdk 35`. Use the Gradle wrapper and a version catalog.
- Use the coding style in `~/.claude/coding-style.md`: no comments, no single-character names, pure functions.
- GitHub Actions: on every push, run `./gradlew test assembleDebug`. On a tag, publish a release with the APK.
- README with a screenshot and install steps. License: MIT.

## Hard rules from the user
1. **Emulator first (top priority).** Test every change in an Android emulator before shipping. Use a headless AVD with API 29 (the same Android version as the P30 Pro). Do this:
   - install the APK with `adb install`
   - set it as the HOME app
   - drive it with `adb shell input` (type commands, press Home)
   - take screenshots with `adb exec-out screencap`
   - check `logcat` for crashes

   Repeat until everything really works. Subagents and self-improvement loops are allowed.
2. **Release on every working version.** Commit, push and tag `vX.Y.Z`. GitHub Actions builds a signed release APK and attaches it to the GitHub Release, so the user can download it on the phone.
3. Record the emulator test procedure as a project skill in `.claude/skills/emulator-test/`.

## Steps
0. Save this plan as `PLAN.md` in the project root, and add a project memory pointing to it, so the work can resume after a break.
1. Set up the Android SDK command-line tools on Arch and scaffold the Gradle project.
2. Write the pure core (parse, resolve, reduce) with unit tests.
3. Build the Compose UI and add the HOME intent filter.
4. Add the status line (clock, date, battery).
5. Create the public GitHub repo, CI and the first release.

## Decisions
- Prefix with several matches: always pick the alphabetically first match (`open s` → `signal`). So `resolveApp` returns `Found` or `NotFound`; there is no `Ambiguous`.
- App names are the label lowercased, spaces → `-` (`Google Maps` → `google-maps`); `open google maps` also works. An exact name beats a longer prefix match (`file` vs `files`).
- Any unknown first word is treated as an app name; `open` without a name prints a usage hint.
- Enter on an empty line just echoes `$` like a shell. History is capped at 500 lines.
- v0.2: built-in terminal keyboard (rows: digits, qwertyuiop, asdfghjkl, tab+zxcvbnm+⌫, `-`+space+enter) replaces the system IME, which never shows. Keys are tap-only (not focusable) so hardware Enter can't "click" a key. Hardware keys are handled in `dispatchKeyEvent`.
- v0.2: on a fresh start, if not the default home app, show the system RoleManager popup. Declining prints a hint; `home` reopens it. Android restarts the process when the role changes, so the pending request is kept in SharedPreferences and reported on resume.
- v0.3: keyboard is German QWERTZ (`1234567890ß`, `qwertzuiopü`, `asdfghjklöä`, tab+`yxcvbnm`+⌫, `- . * / ~`+space+enter).
- v0.3: filesystem metaphor. Apps are files, folders are flat directories under `~` (no nesting). `ls` = current folder (folders first, with `/`); `ls <folder>` filters; any other `ls` argument is a glob (`*`, `?`) over all apps, printed with `folder/` paths. `ls .`/`~`/`..` work. `-a` shows hidden apps as `.name`; `-l` is accepted and ignored.
- v0.3: `hide`/`unhide`/`mv` take several names or globs; a plain name resolves like `open` (exact, then prefix). Hidden apps: not in `ls`, not prefix-matched or tab-completed, but still open by exact name. `rmdir` moves contents back to `~`; there is no `rm` (apps can't be deleted).
- v0.3: config (folders, hidden, placement keyed by `package/activity`) is a TSV file in `filesDir`, saved whenever it changes.
- v0.4: everything is hidden by default (config stores `shown` keys; old v0.3 `hidden` lines are ignored, so after the update all apps are hidden). Hidden apps need the dot everywhere names are typed (`open .x`, `ls .x*`, `mv .x dir`); `mv` and `unhide` also accept a hidden app without the dot, `unhide *` shows everything. A plain name that only matches a hidden app prints a hint.
- v0.4: duplicate labels get stable numbered names (`clock`, `clock-2`, ordered by package); `ls -l` shows package names to tell them apart.
- v0.4: names accept paths: `folder/name`, `~/folder/name`, `./name`. Resolution order: exact in cwd, exact anywhere, prefix in cwd, prefix anywhere.
- v0.4: tab is bash-like: complete to the longest common prefix; if no progress and several matches, print them. Folders complete with a trailing `/`.
- v0.5: `open` (and bare names, and their tab completion) only resolve inside the current folder unless a path is given (`folder/x`, `~/x`); a miss elsewhere prints `x is in tools/: open tools/x`. `mv`/`hide`/`unhide`/`ls` stay global.
- v0.8 (user choice): Android's shade is blocked only on the home screen: when the launcher is resumed but loses window focus (the shade took it), it collapses the shade via `ACTION_CLOSE_SYSTEM_DIALOGS` + `StatusBarManager.collapsePanels` (EXPAND_STATUS_BAR). Rejected: device-owner `setStatusBarDisabled` (needs all accounts removed + adb setup).
- v0.8: the top padding uses the system `status_bar_height` dimen, because `statusBarsIgnoringVisibility` reported 0 on API 29 after a relaunch and pushed the music buttons into the tap-swallowing strip.
- v0.8: no number row; digits are long-press on q…p. Keys with several options (u: 7 ü, o: 9 ö) show a popup on long-press; the first option is preselected and sliding right picks the next. Long-press backspace = delete word (also ctrl+backspace on hardware keyboards).
- Themes: `theme` lists, `theme <name>` switches; stored as a `theme` line in config.tsv (missing or unknown = `green`, so old configs keep the old look). Palettes are pure data in `core/Theme.kt` (ARGB longs); the UI reads them through the `LocalPalette` CompositionLocal. Dock icons stay cached raw and get the theme tint as a draw-time color matrix (luminance → tint), so a theme switch recolors them without reloading. Status/navigation bars follow the theme background via `enableEdgeToEdge(SystemBarStyle)`, light icons on dark themes and dark icons on light ones.
- v0.7: the system quick-settings shade can't be replaced by an app either, so `ctl` (or a swipe down on the terminal's top bar) shows an in-launcher control center: `[x]/[ ]/[-]` switches for wifi, bluetooth, torch, dnd (`[-]` = not available) and `█░` meters with `[-]/[+]` (10% steps) for brightness and media volume. Every control is also a command. Wifi only opens `Settings.Panel.ACTION_WIFI` (apps can't toggle it since API 29); bluetooth uses `BluetoothAdapter.enable/disable` (works on Android 10, falls back to settings); dnd and brightness ask for their special access once, via the settings screen, then work directly. Results are printed to history.
- v0.9: `hotspot` (also a `[x] hotspot` switch in `ctl`) only opens the tethering screen: third-party apps can't toggle the tethering hotspot since API 26 (`startLocalOnlyHotspot` is a different, app-private hotspot). It tries the explicit `com.android.settings/.TetherSettings`, then `Settings$TetherSettingsActivity`, then `Settings.ACTION_WIRELESS_SETTINGS`. State: hidden `WifiManager.isWifiApEnabled` via reflection (greylisted, works on API 29 with ACCESS_WIFI_STATE), else the sticky `WIFI_AP_STATE_CHANGED` broadcast, else `[-]`.
- v0.9: `call <name>` matches contact display names like apps (case-insensitive; exact, then whole-name prefix, then word prefix; alphabetically first wins); the matching is pure in `core/Contacts.kt`, the ContactsContract query in `android/Calls.kt`. Several numbers: the primary one, else the first, and the output says `(primary of 2 numbers)`. Without READ_CONTACTS it asks for READ_CONTACTS + CALL_PHONE and prints a hint instead of blocking; without CALL_PHONE it uses ACTION_DIAL (dialer prefilled). A query that looks like a number is called directly without contacts access. No tab completion for contact names (would need contacts in the pure state).
- v0.6: Android's notification shade can't be restyled by an app, so the terminal's own top bar shows now-playing (first playing media session, else first session) and the latest notification; ongoing and group-summary notifications are skipped. Without access the bar shows `notifications off: type notifs`.
- v0.6: `pin` keeps an ordered list of up to 8 app keys in config.tsv; dock icons are the real app icons recolored to terminal green (luminance → #4AF626), with a letter box as fallback. Pins work for hidden apps too and launches from the dock are logged in history.
- v0.6: the screen always reserves the status bar's height (`statusBarsIgnoringVisibility`) even while the bar is hidden: Android swallows taps in that strip for its swipe-to-reveal gesture, which made the music buttons dead.
- v0.6: the music line is tested with a debug-only fake media session (`src/debug/FakePlayerActivity`), because the emulator has no player with a media session.
- v0.5: history + cwd are saved to `filesDir/session.tsv` in `onStop` and restored in `onCreate`, so they survive app switches and process death (EMUI kills background launchers).
- v0.5: the status bar is hidden while the launcher is shown (transient on swipe); other apps keep theirs.
- v0.5: keyboard rows have at most 10 keys (52dp tall, 6–8dp gaps); ä ö ü ß are long-press on a o u s, shown as small hints on those keys.
- v0.9: `o` = `open`. Aliases live in config.tsv (`alias\tname\tcommand`); only the first word is expanded, chains allowed, each alias at most once per expansion (no loops); `alias`/`unalias` can't be aliased. Expansion happens before pipe splitting, so `alias lg=ls * | grep` works.
- v0.9: pipes only feed `grep [-v]` (case-insensitive substring, chainable). Sources: `ls` (one entry per line, like real `ls` into a pipe), `help`, `notifs`, `alias`; error lines pass through unfiltered; any other source prints an error and does nothing.
- v0.9: ↑/↓ recall (bash-like, draft restored past the newest) sits in the bottom row (`- . * / ~ space ↑ ↓ enter`); last 100 inputs are saved as `recall` rows in session.tsv. `|` and `=` are long-press on `/` and `-`.
- Back does nothing on the home screen.
- Performance (see `docs/performance.md`): no binder calls or disk I/O on the main thread while typing or on Home. The app list lives in a process-wide `AppCatalog` (cached in `filesDir/apps.tsv`, refreshed in the background on resume and package broadcasts); config/session writes go through a background `DiskWriter`; keys fire on pointer down (long-press corrects with ⌫ + option; only ⌫ fires on release); release ships a baseline profile.
- The launcher hides itself from `ls`.
- v0.11 (user choice): buttons only. No keyboard, no text input, no command parser; this replaces every decision above about typing, aliases, pipes, globs, tab, recall, `cd`/`ls` and hidden apps. The log stays: each button echoes its command (`~ $ mv spotify media/music/`).
- v0.11: menus are pure data. `core/Pages.kt` turns a `Menu` into a `Page` of `Choice`s, each `Choice` carries a `Step` (`Go`, `Toggle`, `Launch`, `Run`), and `menuBack` is the only definition of "up". A new feature is a new `Choice`, not new UI.
- v0.11: categories are ordinary folders stored as paths (`media/music`). The eight built-in ones are seeded once (`folders-v2` row in config.tsv) and can be renamed, moved and deleted. An app without a placement goes to the folder named like its guessed category if it exists, else to `main`. `main` is virtual: always there, no subfolders. Deleting a folder moves its apps and subfolders up one level.
- v0.11: folder names are tapped from suggestions or spelled on a letter pad inside the naming menu, the only place where letters are needed.
- v0.11: `hide`/`unhide` are gone; old `shown` and `alias` rows are ignored.
- v0.12: drag and drop. One gesture handler at the root (`ui/Drag.kt`) hit-tests registered sources and targets; what a drop means is pure (`dropStep` in `core/Drag.kt`) and returns the same `Step`s as the buttons. While something is dragged, the menu shows every folder as a target, so any app reaches any folder in one drag. Holding without moving does nothing.
- v0.12: the dock sits directly above the command bar so it never moves while dragging.
- v0.12: `sort apps` shows each app once; reviewed apps are `sorted` rows in config.tsv, so new installs show up again. Apps in `main` come first.
- v0.13 (user choice): the dock only holds what the user puts there, no automatic most-launched apps. It acts as a `dock/` folder in sort mode and while dragging; docked apps also stay in their real folder.
- v0.13: sort mode can uninstall the shown app (`ACTION_DELETE`, preinstalled apps open their app info instead) and delete folders (`Menu.Sort.removing`). Folder deletion is undoable, uninstalling is not.
- v0.12: undo restores folders, placement, pins and sorting, never launches or the theme. It lives in memory only (200 steps).
- v0.12: UI text uses Outfit (the Moss & Night font, bundled from website-style-library v2.0.0); the log and paths stay monospace.
- Versions: AGP 9.5.3 (built-in Kotlin), Compose BOM 2026.12.00, compileSdk 37.2 (Compose needs ≥37.1), targetSdk 35, minSdk 29.
- Release signing key lives outside the repo at `~/.android/keystores/phone-launcher.jks` (+ `.env` with passwords) and as GitHub secrets. Losing it means users must uninstall before updating.

## Verification
- `./gradlew test` runs the pure core tests: parse cases, prefix and ambiguity resolution, and reducer transitions.
- Phone: turn on USB debugging (Settings → About → tap Build number 7×), run `adb install`, press Home, pick the launcher as the default, and launch 3 apps.
- EMUI check: the launcher must survive a reboot and stay the default home app.

## Later ideas
All earlier ideas shipped in v0.9 (aliases, `call`, pipes, ↑ history, themes).
