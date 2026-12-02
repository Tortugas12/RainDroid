# Changelog

All notable changes to **RainDroid** will be documented in this file.

## [0.2.0] - 2026-12-01 (`rev_01`)
### Added
- **Live Media Engine Overhaul**:
  - `RainDroidGlanceWidget` now reads `WidgetSyncCoordinator.KEY_SYNC_REVISION` and collects live `mediaPlaybackController.state`, `sleepTimerManager.state`, and `preferencesRepository.preferencesFlow` inside `provideContent` so media changes render instantly on home-screen widgets.
  - `RainNotificationListenerService` triggers `refreshActiveSessions()` on `onNotificationPosted`/`onNotificationRemoved` and external media broadcasts, with `300ms` post-command re-sync and optimistic Play/Pause feedback in `MediaPlaybackController`.
  - Global and per-source last-played track metadata (`MediaPersistenceCodec`) and disk-cached downsampled cover art (`LiveMediaArtworkCache`) survive idle and device reboot.
  - Artwork/title tap opens the active or last-played media app (`OpenActiveMediaAppActionCallback`); Source Pill tap opens the new translucent **Floating Media Hub (`MediaHubPopupActivity`)** featuring an installed media source grid (`InstalledMediaAppScanner`) with live Playing/Paused dots, scrubbable Seekbar, real-time `STREAM_MUSIC` Volume slider, Audio Output switcher, Sleep Timer chips, and Skip Interval chips.
- **True Proportional 2D Grid Engine (`GridGeometryCalculator`)**: Shared geometry engine across Compose and Glance guaranteeing pixel-identical heights for side-by-side cards and zero bottom dead space when home-screen widgets are stretched vertically.
- **Direct-Manipulation Canvas Editor & 15-Card Catalog**:
  - Replaced form-button resizing with home-screen-style draggable edge & corner resize handles (`detectDragGestures`), drag-to-move snap ghost with live `colSpan×rowSpan` badge, interactive empty `+` cells, `+ Add Row` / `Trim Row` footer, clean `56dp` Top Bar with tappable rename pill, floating contextual toolbar, pinned floating bottom dock, 15-card **Visual Card Gallery Sheet (`AddCardGallerySheet`)**, and compact 3-tab inspector (`StyleStudioSheet`) using clean `.displayName` enum labels.
  - Added 6 new Glance + Compose cards: `ANALOG_CLOCK`, `COUNTDOWN`, `FOCUS_TIMER` (with `FocusTimerActionCallback`), `QUICK_DOCK`, `BATTERY_DETAIL`, and `CUSTOM_BANNER`.
- **Automatic Placement Picker, Custom Widget Library & Graphical Widget Browser**:
  - Removed `configuration_optional` from all `res/xml/widget_info_*.xml` files so placing a new widget automatically launches the Placement Picker (**My Saved Widgets** | **Pre-Made Templates** | **Start Blank**).
  - Upgraded Room 3 to `version = 2` with `SavedWidgetDesignEntity`, `SavedWidgetDesignDao`, non-destructive `MIGRATION_1_2`, and 6 curated `BuiltInWidgetTemplates`.
  - Rebuilt `WidgetsHubScreen` into a Graphical Visual Widget Browser using `CanvasMiniaturePreview` thumbnails and moved `.rainskin.json` export/import cleanly into Settings -> Backup & System.

## [0.1.0] - 2026-12-01
### Added
- **Rainmeter-Inspired Skin Engine**: `SurfaceStyle` (`FRAMELESS`, `FROSTED_GLASS`, `SOLID_CARD`, `GRADIENT`, `IMAGE_BACKDROP`), `MeterStyle` (`LINEAR_BAR`, `CIRCULAR_GAUGE`, `SEGMENTED_PILL`, `TEXT_ONLY`), per-card `CardStyleOverride`, 5 built-in starter Skin Packs (*Obsidian HUD*, *Frosted Glass Deck*, *Editorial Minimal*, *Cyber Telemetry*, *Studio Paper*), and `.rainskin.json` export/import.
- **Custom Vector Icon Registry**: 60 bespoke `ic_rd_*.xml` Android Vector Drawables mapped centrally in `RainDroidIcons` with zero raw Unicode emojis.
- **Jetpack Glance 1.2.0 Widget Suite**: Unified `RainDroidGlanceWidget` with `SizeMode.Exact`, Android 17 pre-`provideContent` bitmap hoisting, circular arc gauge Canvas renderer, zero-bitmap `onCompositionError` fallback, 12 zero-arg `ActionCallback`s, and 4 widget archetypes (`FullDeckReceiver`, `ModularGridReceiver`, `SmartFolderTileReceiver`, `CommandPillReceiver`).
- **Reliable Media & Notification Engine**: Exported `RainNotificationListenerService`, dual-path session discovery on `mainHandler`, 7 source adapters + Generic fallback, 4-stage serialized background wake pipeline, real-time `SystemVolumeObserver`, wake-lock-free `SleepTimerManager`, and read-only Active Session Inspector.
- **Floating Smart Folders & Hidden Widgets (`DeckPopupActivity`)**: Anchor-clamped translucent Compose overlay hosting Apps, Shortcuts, and interactive Compose Media, Month Calendar, Notes/Checklists, and Telemetry panels on a polymorphic Room 3 schema (`EXTERNAL_APPWIDGET_HOOK` reserved for Rev 02).
- **Floating Command Palette & Quick Settings Tile**: Spotlight search (`Ctrl+K`, Command Pill, `RainCommandTileService`) with fuzzy ranking, arithmetic/unit evaluator, and `note:`/`todo:` quick capture.
- **Lean 3-Destination Widget Studio & 5-Domain Settings**: Adaptive `NavigationBar` / `NavigationRail` shell, Interactive Visual Grid Canvas Editor with live wallpaper preview, functionally isolated 5-domain Settings, JSON v2 full backup/restore, and Open-Meteo 3-day weather with typed error surfacing.
