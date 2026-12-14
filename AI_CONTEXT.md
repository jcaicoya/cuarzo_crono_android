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
* Tests: `app/src/test` (JUnit 4), ported one to one from the iOS tests

## Current state

The code is still the original V1 (one `MainActivity.kt`: wheels setup → workout with colors and
beeps, no persistence) while the port goes step by step (see `NEXT_STEPS.md`). V1 pieces are
replaced as each step lands.

## Design Philosophy

Clarity over features · Visibility over decoration · Reliability over animation · One screen, one
purpose. The app is a digital training clock, not a fitness platform.
