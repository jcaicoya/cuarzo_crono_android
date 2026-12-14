# AI_CONTEXT.md

## Application Goal

**Cuarzo Crono** (brand: Cuarzo Polar) for Android: a **simple, highly visible interval training
timer** for station-based training, meant to be placed on the floor or a table (tablet and phone).
Offline, lightweight, single-purpose.

This app is being **rebuilt to match the iOS app 1.0** (`../cuarzo_crono_apple`, published to the
App Store first). The iOS `AI_CONTEXT.md` is the **behavior specification**: screens, workout
logic, limits, names, settings and texts. This document records only what is specific to Android
and the decisions taken while porting. When both disagree on behavior, ask before choosing.

## Identity

* Application id / namespace: `com.cuarzopolar.cuarzocrono` (final: cannot change after the first
  Google Play upload). Lowercase, like the other Cuarzo Polar Android app (`com.cuarzopolar.permission`)
* App name "Cuarzo Crono" in every language (`app_name`, not translatable)
* Icon: adaptive icon, Cuarzito on black (the iOS app icon, `design/cuarzito_crono.png` is the
  original artwork). Foreground `mipmap-*/ic_launcher_foreground.png`: the icon fills the 72 dp
  visible area of the 108 dp canvas; background `@color/black`. No monochrome (themed) icon yet
* Languages: English (`values/`) and Spanish (`values-es/`); `xml/locales_config.xml` offers both
  in the system's per-app language setting (Android 13+)
* Always dark: window theme `Theme.CuarzoCrono` (black) and Compose `CuarzoCronoTheme`
  (black background, iOS system blue accent `#0A84FF`)

## Tech

* Kotlin, Jetpack Compose, Material 3, single activity; minSdk 26, target/compile SDK 36
* Android Studio (bundled JBR); the user owns builds, tests and installs
* Every step adds its tests (unit tests for the logic, Compose UI tests for the flows)

## Architecture (as ported so far)

* `engine/`: plain Kotlin, no Android dependencies, unit-tested on the JVM
  * `WorkoutPlan`: flat list of `Interval`s (rest/training, duration, round, station, stations
    in round, exercise name); `WorkoutPlan.uniform(...)` builds the unnamed same-times plan
  * `WorkoutEngine`: same behavior as the iOS engine (ready seconds, cues, skip ⏮/⏭, set
    remaining, totals, progress). Time is a monotonic instant in nanoseconds passed to every
    core operation (`resume(now)`, `tick(now)`…); the overloads without `now` read the injected
    clock (`System.nanoTime` by default). It has no refresh loop: the workout screen polls
    `tick()` and reads the state
* `model/`: plain Kotlin (Android only behind `KeyValueStore`), unit-tested on the JVM
  * `Workout` / `Exercise`: same fields, defaults, limits (10 rounds, 20 exercises, 1 s … 10 min)
    and JSON names as iOS; `plan()`, `limited()`, `hasCustomization`, `Workout.defaultBasic()`.
    Ids are uppercase UUID strings
  * `WorkoutLibrary`: same rules as iOS (Basic always first and never deleted, 10 workouts,
    duplicate with next free name, reset Basic, unique names ignoring case/accents/spaces,
    "Basic"/"Básico" reserved, exercise names for suggestions). File `workouts.json`, format v2,
    the iOS format; written to a temporary file and renamed. Unreadable files and files from a
    newer version are moved aside (`workouts-unreadable-<timestamp>.json`). Changes are
    published in `workoutsFlow` (StateFlow) for Compose. No legacy quick-workout migration: the
    Android V1 never persisted anything, so Basic always starts with the "Reset Basic" values
  * `AppSettings` (language, colors, ready seconds, sound, tone per cue; iOS defaults and JSON
    names) and `SettingsStore` (JSON under key `appSettings`, `settingsFlow`, `update { }`,
    `resetSettings()`); `SharedPreferencesStore` in the app, `InMemoryStore` in tests
  * `Tone` catalog (generated tones: frequency/duration segments), `ClockFormat`,
    `DurationParts`, `NameSuggestions`
  * JSON (kotlinx.serialization): missing keys → defaults, unknown keys and unknown enum values
    ignored, out-of-range values clamped by `limited()`. Unlike iOS, a value of the wrong type
    makes the whole file unreadable (then backed up / settings reset to defaults)
* `ui/Proportions.kt`: **every size is a named fraction of the window's shorter side; no
  literal sizes in screens.** `Proportion` has the same names and fractions as the iOS table, so
  both apps look the same (on a 360 dp phone body text is ≈ 16.3 dp, close to Material).
  `WorkoutLayout` holds the ring-relative values. `ProvideScreenMetrics` measures the window
  once at the root (`BoxWithConstraints`; the activity must draw edge to edge so it gets the
  whole window and rotation or the keyboard change nothing) and provides `LocalMetrics`;
  `LocalMetrics.current(Proportion.X)` gives a Dp and `textSize(Proportion.X)` a text size that
  ignores the system font scale (as on iOS). System controls (dialogs, keyboard, switches) keep
  their own sizes
* `model/WorkoutEditor`: the iOS editor logic (two levels, save validation and automatic
  names, rounds/customized rounds, exercises, limits). Instead of drag and drop, exercises move
  one place up or down (`canMove` / `move`). `hasChanges` ignores exercise ids
* Screens (`ui/`), Compose, single activity drawing edge to edge (`MainActivity`, light system
  bar icons, `adjustResize`); every screen keeps clear of bars, cutout and keyboard itself
  (`AppScreen`: top bar, `LazyColumn` of sections, optional bottom bar). The top bar is ours,
  so its buttons are proportional too. Look: iOS dark grouped lists (`ui/theme/Color.kt`)
  * `CuarzoCronoApp(library, settings, player)`: theme, `ProvideScreenMetrics`, default text
    style, navigation (`home`, `detail/{id}`, `editor/{id|new}`, `workout/{id}`, `settings`). Stores and the tone player are created once in `AppDependencies`
    (`filesDir/workouts.json`, SharedPreferences "settings", `BeepPlayer`) and passed in, so UI
    tests use throwaway storage and `TonePlayer.Silent`
  * The activity handles rotation itself (`configChanges`): screens keep their state (editor,
    running workout) instead of being recreated
  * `HomeScreen`: ⚙︎ top right, centered title with Cuarzito, workouts (Basic first, "rounds ·
    exercises · total"), "New workout" (disabled with a footer at 10). **Long press** a row →
    menu Duplicate (not when full) / Delete (not Basic, confirmed)
  * `DetailScreen`: read-only summary, exercises when customized, Edit, Start (bottom bar)
  * `editor/EditorFlow`: **full screen** (✕ Cancel / Save; system Back = Cancel, asks when there
    are changes), its own nested navigation for the round and exercise screens on one
    `WorkoutEditor`. Simple level + "Customize exercises" (unfolded when the workout has
    customization; unfolding scrolls to it). Exercise screen: name with suggestions, own
    times (switch + −/+ in 5 s steps), Move up / Move down, Delete
  * `workout/WorkoutScreen`: port of the iOS `WorkoutView` (same layout, `WorkoutLayout`
    proportions and behavior). The engine is plain Kotlin: a main-thread `Handler` polls it every
    50 ms and an `EngineState` version changes only when what it shows changes. Texts shrink to
    fit like iOS `minimumScaleFactor` (`FittingText`, measured before drawing). Screen kept on,
    system bars hidden (swipe shows them), auto-pause on `ON_STOP`, system Back = pause + "End
    workout?". Ring handle: drag with a haptic tick per second; TalkBack adjusts it ±1 s
  * Tones: `audio/ToneSynth` (same synthesis as iOS) + `BeepPlayer` (static `AudioTrack`s on a
    private thread, media stream: sounds in silent mode, mixes with music, media volume)
  * `SettingsScreen`: the iOS sections (language, colors, ready duration, sound and tones,
    Reset Basic, restore defaults, support and privacy links). Pickers are centered dialogs
    (radio list; choosing a tone plays it). Colors: our own dialog (Android has no system
    color picker) with a preset palette, hue / saturation / brightness sliders and a preview
  * Language (`AppLocale`, `MainActivity`): Android 13+ uses the system per-app language
    (`LocaleManager`; also in Android Settings › Apps), read into the setting at launch;
    before 13 the activity wraps its context and recreates itself. Every change of the setting
    (picker or Restore defaults) is applied; the same language does nothing
  * Confirmations are centered `AlertDialog`s with Cancel (never popups anchored to a view)
  * Test tags follow the iOS accessibility identifiers (`workouts.*`, `detail.*`, `editor.*`,
    `round.*`, `exercise.*`, `workout.*`, `settings.*`)
* Tests: `app/src/test` (JUnit 4), ported from the iOS tests; `app/src/androidTest` Compose UI
  tests (`CuarzoCronoUiTest`, device or emulator)

## Current state

Every screen of iOS 1.0 is ported (A4 Home, detail, editor; A5 workout; A6 settings). Next:
screenshots and the Google Play listing (A7).

## Design Philosophy

Clarity over features · Visibility over decoration · Reliability over animation · One screen, one
purpose. The app is a digital training clock, not a fitness platform.
