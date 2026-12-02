# RainDroid

**Rainmeter-inspired widget-first HUD canvas, live floating Media Hub, Smart Folder deck, and Spotlight device assistant for Android 17 (phones, tablets, foldables, and desktop/Googlebook OS).**

## Key Features
- **Live Media Engine & Floating Media Hub (`MediaHubPopupActivity`)**: Real-time Jetpack Glance widget synchronization (`KEY_SYNC_REVISION` + `StateFlow` observation), optimistic Play/Pause with `300ms` post-command session sync, persistent global & per-source last-played track and disk-cached cover art across idle/reboot, 1-tap artwork launch to the active player, and a translucent **Floating Media Hub** popup with installed media source switcher + live Playing/Paused dots, scrubbable Seekbar, real-time `STREAM_MUSIC` volume slider, Audio Output switcher, Sleep Timer, and Skip Interval controls.
- **True Proportional 2D Grid Engine (`GridGeometryCalculator`)**: Shared geometry calculator across Compose and Glance guaranteeing pixel-identical sibling heights and zero dead space when home-screen widgets are stretched vertically.
- **Play-Store-Grade Direct-Manipulation Canvas Editor (`WidgetCanvasActivity`)**: Full-bleed live-data canvas with home-screen-style draggable edge & corner resize handles, drag-to-move snap ghost, interactive empty `+` grid cells, `+ Add Row` / `Trim Row` controls, 15-card Visual Gallery Sheet, and a compact 3-tab inspector.
- **Automatic Placement Picker & Graphical Widget Browser (`WidgetsHubScreen`)**: Dropping any RainDroid widget onto the home screen launches the Placement Picker (**My Saved Widgets** | **Pre-Made Templates** | **Start Blank**) with real `CanvasMiniaturePreview` thumbnails and 1-tap placement.
- **15 Modular Cards**: Digital Clock, Analog Clock, Weather, Countdown, Focus Timer, Media Hub, Calendar, Notifications, Notes/Checklists, Custom Banner, System Telemetry, Battery Detail, Smart Folder, Quick App Dock, and Command Pill.
- **Rainmeter-Style Skin Engine & Frameless Wallpaper HUDs**: Switch widgets or individual tiles between `FRAMELESS`, `FROSTED_GLASS`, `SOLID_CARD`, `GRADIENT`, and `IMAGE_BACKDROP`, with 5 built-in starter Skin Packs, 6 curated Widget Templates, and `.rainskin.json` export/import in Settings -> Backup.
- **Floating Smart Folders (`DeckPopupActivity`) & Command Palette (`CommandPaletteActivity`)**: Anchor-clamped translucent overlays with Apps, Shortcuts, Hidden Compose Widgets, fuzzy search (`Ctrl+K`), inline math/unit evaluator, and `note:`/`todo:` quick capture.

## Tech Stack
- **Android 17**: `compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`, AGP `9.3.3`, Kotlin `2.3.20`, KSP `2.3.6`
- **UI & Widgets**: Jetpack Compose BOM `2026.11.01`, Material 3 Adaptive `1.3.0`, Jetpack Glance `1.2.0`
- **Persistence & Sync**: Room 3 (`androidx.room3` `3.0.3`, schema v2 with `MIGRATION_1_2`), DataStore Preferences `1.3.0`, WorkManager `2.12.0`
- **Custom Vector Iconography**: 60 bespoke `24dp` uniform-stroke `ic_rd_*.xml` vector drawables (zero raw Unicode emojis)

## Building & Testing
```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```
The debug APK is produced at `app/build/outputs/apk/debug/RainDroid-debug.apk`.

See [ARCHITECTURE.md](ARCHITECTURE.md) for engineering invariants and design contracts.

## License
MIT License — Copyright (c) 2026 Tortugas12. See [LICENSE](LICENSE).
