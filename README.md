# RainDroid

**Rainmeter-inspired widget-first HUD canvas, floating Smart Folder deck, and Spotlight device assistant for Android 17 (phones, tablets, foldables, and desktop/Googlebook OS).**

## Key Features
- **Rainmeter-Style Skin Engine & Frameless Wallpaper HUDs**: Switch widgets or individual tiles between `FRAMELESS` (`0%` fill, `0dp` border), `FROSTED_GLASS`, `SOLID_CARD`, `GRADIENT`, and `IMAGE_BACKDROP`.
- **5 Curated Starter Skin Packs & `.rainskin.json` Sharing**: Ships with *Obsidian HUD*, *Frosted Glass Deck*, *Editorial Minimal*, *Cyber Telemetry*, and *Studio Paper*, plus portable single-skin export/import.
- **Composable Telemetry Meters**: Render Battery, RAM, and Storage as **Circular Arc Gauges** (pre-rendered downsampled Glance-safe bitmaps), **Linear Bars**, **Segmented Pills**, or **Text Only**.
- **Interactive Visual Grid Canvas (`WidgetCanvasActivity`)**: Live data-backed wallpaper preview, direct drag-and-drop tile repositioning, span resizing, and per-card `CardStyleOverride` styling.
- **Hidden-Widget Smart Folders (`DeckPopupActivity`)**: Compact home-screen tiles opening anchor-clamped, scrollable translucent overlays with Apps, Web/Deep-Link Shortcuts, and Hidden Interactive Compose Widgets (Media Player + Volume + Sleep Timer, Month Calendar, Notes/Checklists, Device Telemetry). Polymorphic schema reserves `EXTERNAL_APPWIDGET_HOOK` for Rev 02 `AppWidgetHost` support.
- **Reliable Media & Notification Engine**: Exported `RainNotificationListenerService`, dual-path session discovery (`MediaSessionManager` on `mainHandler` + `StatusBarNotification` fallback), 7 dedicated player adapters + Generic fallback, 4-stage serialized background wake pipeline, capability-gated Shuffle/Like, real-time volume sync, and an **Active Session Inspector** in Settings.
- **Floating Command Palette (`CommandPaletteActivity` + Quick Settings Tile)**: Launch via Command Pill widget, `Ctrl+K`, or Quick Settings Tile for fuzzy app/folder/note search, inline math/unit conversions (`=128*4`, `72f to c`), and `note:` / `todo:` quick capture.
- **On-Widget Interactive Checklists & Resilient Open-Meteo Weather**: Tap checkboxes directly on home-screen widgets; 3-day weather forecast with 30-min caching and typed error reporting.

## Tech Stack
- **Android 17**: `compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`, AGP `9.3.3`, Kotlin `2.3.20`, KSP `2.3.6`
- **UI & Widgets**: Jetpack Compose BOM `2026.11.01`, Material 3 Adaptive `1.3.0`, Jetpack Glance `1.2.0`
- **Persistence & Sync**: Room 3 (`androidx.room3` `3.0.3`), DataStore Preferences `1.3.0`, WorkManager `2.12.0`
- **Custom Vector Iconography**: 60 bespoke `24dp` uniform-stroke `ic_rd_*.xml` vector drawables (zero raw Unicode emojis)

## Building & Testing
```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```
The debug APK is produced at `app/build/outputs/apk/debug/RainDroid-debug.apk`.

See [ARCHITECTURE.md](ARCHITECTURE.md) for engineering invariants and design contracts.

## License
MIT License — Copyright (c) 2026 Tortugas12. See [LICENSE](LICENSE).
