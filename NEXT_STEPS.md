# NEXT_STEPS

Goal: rebuild the Android app to match the iOS app 1.0 (`../cuarzo_crono_apple`, behavior spec in
its `AI_CONTEXT.md`), then publish on Google Play. Android specifics: `AI_CONTEXT.md`.

## Port of iOS 1.0
- [x] A0. Repository setup: `NEXT_STEPS.md`, new `AI_CONTEXT.md`; package and application id
  `com.cuarzopolar.cuarzocrono`, project "CuarzoCrono"; app name "Cuarzo Crono"; Cuarzito
  adaptive icon; English + Spanish resources and per-app language config; always-dark theme
  (Gradle JVM: 21)
- [x] A1. Workout engine and plan (monotonic time, ready seconds, cues, skip back/forward, set
  remaining, progress); unit tests ported from the iOS tests
- [x] A2. Data: settings (language, colors, ready, sound and tones) and workout library (Basic
  always first, limits, unique names, next free name, JSON file with tolerant decoding and
  backup of unreadable files); unit tests; kotlinx.serialization added
- [x] A3. Proportional sizes: every size is a named fraction of the window's shorter side, the
  same table as iOS (`ui/Proportions.kt`, `LocalMetrics`, `textSize`); unit tests
- [x] A4. Home (list, Basic first, new, duplicate, delete, limits), read-only detail, two-level
  editor (simple level + "Customize exercises"), round and exercise screens; Compose UI tests
  (decided: editor full screen, long press for Duplicate/Delete, Move up/down instead of drag;
  V1 removed)
- [x] A5. Workout screen: ring, phase colors, tap to pause, ⏮ ▶ ⏭, end workout, drag the ring,
  immersive, screen kept on, generated tones; UI tests (tones on the media stream; rotation
  handled by the activity so the workout and the editor keep their state)
- [x] A6. Settings: language, colors, ready duration, sound and tones, Reset Basic, restore
  defaults, support and privacy links (color picker: palette + hue/saturation/brightness
  sliders; language: system per-app language on Android 13+)
- [ ] A7. Screenshots, Google Play listing (es/en), release build and signing
  - [x] Play Console personal developer account created (2026-12-14, brand's Google
    account, developer name "Cuarzo Polar", website https://cuarzopolar.es)
  - [x] Identity and contact phone verified (2026-12-15); device verification not requested
  - [ ] Release build: R8, version 1.0 (1); upload key created by the user (kept outside the
    repository), Play App Signing
  - [ ] Screenshots (`ScreenshotTest`, iOS sample workouts, es/en): phone 1080 × 1920 and 10"
    tablet emulators; Play rejects images longer than twice their width
  - [ ] Icon 512 × 512 and feature graphic 1024 × 500
  - [x] Listing texts in `tienda/FICHA.md` (es/en, from the iOS listing)
  - [x] Play Console: app created, declarations completed (answers in `tienda/FICHA.md`),
    store settings (2026-12-15)
  - [ ] Play Console: paste the listing texts (es-ES, en-US) and upload the graphics; choose
    the countries when creating the closed test
  - [ ] Closed test with at least 12 testers for 14 days (new personal account), then apply
    for production access and publish
  - [ ] Website: add the Google Play link on cuarzopolar.es

## Later
- Whatever the iOS app adds after 1.0 (rest between rounds, voice announcements…)
