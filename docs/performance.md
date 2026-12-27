# Performance

Goal: every keypress visible in the next frame, Enter launches at once, Home shows a ready terminal at once, fast cold start, no jank.

## Latency sources found and fixes

| # | Source | Where it hurt | Fix | Expected impact |
|---|---|---|---|---|
| 1 | `loadApps` (PackageManager `queryIntentActivities` + `loadLabel` per app) ran **on the main thread in every `onResume`** | every Home press, cold start | `android/AppCatalog`: process-wide app list, read from a cache file (`apps.tsv`) at start, refreshed on a background thread on resume and on `PACKAGE_ADDED/REMOVED/CHANGED/REPLACED` broadcasts; collected as a `StateFlow` | removes ~100-400 ms of main-thread work per Home press on a phone with 150 apps; Home shows a ready terminal right away |
| 2 | 1 Hz poll on the main thread: battery sticky broadcast, media sessions, wifi/bt/dnd/brightness/volume, and the torch camera lookup (`cameraIdList` + `getCameraCharacteristics` for every camera, a binder call to cameraserver each) | periodic dropped frames, also right after every Home press (the poll restarts on `STARTED`) | poll runs on `Dispatchers.Default`; controls are only read while the control panel is open; the torch camera id is looked up once per process | no binder calls on the main thread while typing; no 1 Hz jank |
| 3 | Keys fired on **finger up** (`waitForUpOrCancellation`) | every keypress waited for the tap to end (~50-120 ms) | keys fire on **pointer down**; a long-press replaces the typed character (`⌫` + option). Only `⌫` still fires on up, because its long-press (delete word) can't be expressed as a correction of a single delete | perceived key latency drops to one frame |
| 4 | Stale `onPress` captured by `pointerInput(key)` | after an install/uninstall the keyboard kept passing the old app list to `Event.Pressed` | `rememberUpdatedState(onPress)` | correctness |
| 5 | Session (up to 500 lines) and config written **synchronously before** the launch effect ran | Enter -> app launch waited for a file write | `android/DiskWriter`: single background thread, latest write per file wins, atomic tmp+rename as before | Enter launches immediately; no disk I/O on the main thread |
| 6 | Dock icons loaded with `getActivityIcon` + `toBitmap` **inside composition** on first use, and the dock list rebuilt on every keystroke | cold start (up to 8 icons), every keypress recomposed the dock | icons load on the `AppCatalog` background thread into a `StateFlow`; the dock list is `remember`ed on pinned keys, apps and icons | cold start no longer blocked by icon decoding; typing doesn't recompose the dock |
| 7 | `statusBarHeightPx` (`getIdentifier`, a by-name resource lookup) and `noticeSummary` evaluated on every recomposition, i.e. every keypress | every keypress | computed once / `remember`ed | smaller per-key cost |
| 8 | Notifications mapped (`getApplicationInfo` + label per notification) on the main thread on every resume and every posted notification | Home press, incoming notifications | mapped on `Dispatchers.Default`, latest refresh wins | no binder calls on main |
| 9 | History auto-scroll used `LaunchedEffect(history.size)` + `scrollToItem` | new output appeared one frame late; once history hit the 500-line cap the size stopped changing, so it **stopped auto-scrolling** | `SideEffect` + `requestScrollToItem` (applied in the same frame's measure), `contentType` per line kind | output visible in the same frame, cap bug fixed |
| 10 | Cursor blink recomposed the input line twice a second | small, constant | blink drives `graphicsLayer { alpha }` (draw only); the cursor stays solid while typing | no recomposition from the blink |
| 11 | `withUniqueNames` sorted with a comparator that recompiled a `Regex` on every comparison and folded with O(n^2) list/set copies; `commandName` compiled a `Regex` per call | app list refresh, every `resolveApp` | regex compiled once; sort on precomputed names; one local `HashSet` | refresh work drops from O(n^2) to O(n log n); property test shows identical results |
| 12 | No app baseline profile: launcher code and Compose ran interpreted/JIT after install | cold start, first keypresses after every update | `src/main/baseline-prof.txt` (app, Compose, coroutines, Kotlin) + explicit `profileinstaller`; release also gets `isShrinkResources` | AOT-compiled hot paths; typically 20-40 % faster cold start and less first-frame jank |
| 13 | Activity recreated on some config changes (locale, font scale, SIM/mcc) | rare, but a full cold start of the UI | extra `configChanges` | no recreation |

## v0.10

The own keyboard, the top bar and the shade blocker are gone, which makes rows 2, 3, 4, 7 and 10 obsolete. Also fixed:

| Source | Fix |
|---|---|
| 1 Hz poll of battery, media sessions and shade state whenever Home was visible | removed; only the open control center refreshes, once per second |
| Cursor blink woke the app twice a second | no blink while idle, so an idle home screen does no work |
| `applyControl` read all switches and levels on the main thread for every tap | reads only the one it changes, on a background thread |
| `call` loaded all contacts on the main thread | background thread |
| App list and labels reloaded on every resume | only at process start, on package broadcasts and on configuration changes |
| Icons appeared only after the whole set was loaded | published in batches of five; the dock comes first |

Not changed, on purpose:
- The starting window stays enabled: the theme's dark `windowBackground` makes it look like the terminal itself, which is the fastest-looking cold start.
- `reduce` per tap is O(1) or O(apps) (folder changes), under 1 ms for a few hundred apps, so no extra index was added.
- `launchMode=singleTask`, `resumeWhilePausing`, `clearTaskOnLaunch` were already right for an instant Home.

## v0.11

Typing is gone, so row 5 (Enter) and every "keypress" above now means a button tap.

## v0.12

The dragged icon follows the finger in the placement phase, and fills, scales and progress bars animate in the draw phase, so dragging doesn't recompose the lists. Frames are only requested while something is dragged or animating; an idle home screen still does no work. Icons are cached at 72 dp instead of 40 dp because the sort card shows them large.

## Measuring (release APK, real phone)

```bash
pkg=io.github.leonardroepcke.launcher
adb shell am force-stop $pkg
adb shell am start -W -n $pkg/.MainActivity               # cold start: TotalTime
adb shell input keyevent KEYCODE_HOME                     # warm: launch an app first, then
adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME   # Home: TotalTime
adb shell cmd package compile -m speed-profile -f $pkg     # apply the baseline profile now instead of at idle
adb shell dumpsys gfxinfo $pkg reset
# open categories and apps for 10 s, scroll history
adb shell dumpsys gfxinfo $pkg | grep -E "Janky|percentile"
```

Compare against the previous release; debug builds of Compose are several times slower and not representative.
