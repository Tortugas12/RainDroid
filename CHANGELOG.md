# Changelog

All notable changes to **RainDroid** will be documented in this file.

## [0.1.0] - 2026-12-01
### Added
- **Rainmeter-Inspired Skin Engine**: `SurfaceStyle` (`FRAMELESS`, `FROSTED_GLASS`, `SOLID_CARD`, `GRADIENT`, `IMAGE_BACKDROP`), `MeterStyle` (`LINEAR_BAR`, `CIRCULAR_GAUGE`, `SEGMENTED_PILL`, `TEXT_ONLY`), per-card `CardStyleOverride`, 5 built-in starter Skin Packs (*Obsidian HUD*, *Frosted Glass Deck*, *Editorial Minimal*, *Cyber Telemetry*, *Studio Paper*), and `.rainskin.json` export/import.
- **Custom Vector Icon Registry**: 60 bespoke `ic_rd_*.xml` Android Vector Drawables mapped centrally in `RainDroidIcons` with zero raw Unicode emojis.
- **Jetpack Glance 1.2.0 Widget Suite**: Unified `RainDroidGlanceWidget` with `SizeMode.Exact`, Android 17 pre-`provideContent` bitmap hoisting, circular arc gauge Canvas renderer, zero-bitmap `onCompositionError` fallback, 12 zero-arg `ActionCallback`s, and 4 widget archetypes (`FullDeckReceiver`, `ModularGridReceiver`, `SmartFolderTileReceiver`, `CommandPillReceiver`).
- **Reliable Media & Notification Engine**: Exported `RainNotificationListenerService`, dual-path session discovery on `mainHandler`, 7 source adapters + Generic fallback, 4-stage serialized background wake pipeline, real-time `SystemVolumeObserver`, wake-lock-free `SleepTimerManager`, and read-only Active Session Inspector.
- **Floating Smart Folders & Hidden Widgets (`DeckPopupActivity`)**: Anchor-clamped translucent Compose overlay hosting Apps, Shortcuts, and interactive Compose Media, Month Calendar, Notes/Checklists, and Telemetry panels on a polymorphic Room 3 schema (`EXTERNAL_APPWIDGET_HOOK` reserved for Rev 02).
- **Floating Command Palette & Quick Settings Tile**: Spotlight search (`Ctrl+K`, Command Pill, `RainCommandTileService`) with fuzzy ranking, arithmetic/unit evaluator, and `note:`/`todo:` quick capture.
- **Lean 3-Destination Widget Studio & 5-Domain Settings**: Adaptive `NavigationBar` / `NavigationRail` shell, Interactive Visual Grid Canvas Editor with live wallpaper preview, functionally isolated 5-domain Settings, JSON v2 full backup/restore, and Open-Meteo 3-day weather with typed error surfacing.
