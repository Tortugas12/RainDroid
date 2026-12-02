# Changelog

All notable changes to **RainDroid** will be documented in this file.

## [2.0.0] - 2026-12-01 (`rev_02`)
### Fixed (Root-Cause Engineering Fixes)
- **Media Engine Lifecycle & Global Observer (`RainDroidApplication`, `MediaHubPopupActivity`, `RainNotificationListenerService`)**:
  - Started `SystemVolumeObserver` once for the process lifetime in `RainDroidApplication.onCreate()` and removed the destructive `systemVolumeObserver.stop()` call from `MediaHubPopupActivity`'s `DisposableEffect.onDispose`.
  - Added automatic `NotificationListenerService.requestRebind()` on app startup (`requestRebindIfPermitted`) plus a 1-tap `forceRebind()` recovery flow with a 1.5 s `PackageManager` component-toggle fallback.
  - Added dual `300 ms` + `900 ms` post-command session sync with `AudioManager.isMusicActive` truth reconciliation so widgets never miss `STATE_BUFFERING -> STATE_PLAYING` transitions.
- **Non-Destructive `ActiveMediaSessionRegistry` & Active-Playing Promotion**:
  - Eliminated destructive `activeControllers.clear()` wiping by maintaining separate merged `sessionManagerControllers` and `notificationTokenControllers` maps, registering `MediaController.Callback` (`onPlaybackStateChanged`, `onMetadataChanged`, `onExtrasChanged`, `onSessionDestroyed`) and `MediaControllerCompat.Callback` (`onShuffleModeChanged`, `onMetadataChanged`, `onPlaybackStateChanged`) only when a token is newly observed.
  - Added immediate **Active-Playing Promotion** (automatically promoting any `STATE_PLAYING`/`STATE_BUFFERING` source outside a 15-second manual switch grace window and pausing the previous source) and duration-clamped live position extrapolation.
- **Complete 6-Stage Cold-Start Wake & First-Click Command Pipeline (`AndroidMediaSystemBridge`)**:
  - Fixed `MediaBrowser` wake so it no longer disconnects immediately inside `onConnected()`; instead it creates and registers `MediaController(appCtx, browser.sessionToken)`, dispatches the requested command immediately, and keeps the browser connected for `2500 ms`.
  - Enabled cold-start `wakeAndDispatch()` for **all** transport commands (`PLAY_PAUSE`, `PLAY`, `PAUSE`, `NEXT`, `PREVIOUS`, `SKIP_FORWARD`, `SKIP_BACKWARD`) instead of returning `false` on `controller == null`.
  - Added Stage 2 `MediaSessionService` / `MediaSession2Service` bind wake, bitmask-aware `dispatchControllerMediaKey` fallback, adapter `preferNativeSkipAction` + `PlaybackState.CustomAction` skip matching, and `withCompatReady` 150 ms guard for Shuffle/Like.
  - Added un-debounced `WidgetSyncCoordinator.requestImmediateMediaRefresh()` targeting active widgets containing a `MEDIA` tile.
- **Exact Design Widget Pinning & Native Pin Previews (`WidgetsHubScreen`, `PinWidgetConfirmedReceiver`, `WidgetReceivers`, `res/xml/widget_info_*.xml`)**:
  - Passed `designId` through `AppWidgetManager.requestPinAppWidget` via an explicit `PendingIntent` targeting `PinWidgetConfirmedReceiver` plus a 30-second `pendingPinDesignId` fallback in `BaseRainDroidWidgetReceiver.onUpdate` and `RainDroidGlanceWidget.provideGlance`.
  - Added static dark-glass XML `previewLayout` resources (`widget_preview_full_deck.xml`, `widget_preview_modular_grid.xml`, `widget_preview_smart_folder.xml`, `widget_preview_command_pill.xml`) to eliminate `"Couldn't add widget"` launcher pin previews.
- **Theme Contrast & Dark-on-Dark Text Fix (`RainDroidTheme`, `ThemeModels`, `MediaHubPopupActivity`, `DeckPopupActivity`, `CommandPaletteActivity`, `RainPrimitives`)**:
  - Explicitly passed `contentColor = MaterialTheme.colorScheme.onSurface` to every translucent `Surface(color = ...copy(alpha = ...))` and provided `LocalContentColor` inside `RainCard`.
  - Completed WCAG AA-audited Material 3 `ColorScheme` (`ColorMath.auditThemePalette`) populating all `surfaceContainer*`, `primaryContainer`, `onPrimaryContainer`, `secondaryContainer`, and `onSecondaryContainer` tokens across every preset.
- **Canvas Polish & Junk Media Source Filtering**:
  - Defaulted `CardStyleOverride.showHeader = false` across all cards and built-in skin packs.
  - Offset edge and corner resize handles outward (`-6.dp` / `+6.dp` with `zIndex(3f)` and `28dp` touch slop) in `InteractiveGridCanvas` so interior tile text is never clipped.
  - Replaced unfiltered `MediaBrowserService` scanning with a strict non-media/system denylist + curated 25-app media allowlist + user `pinnedMediaPackages` / `hiddenMediaPackages` overrides.

### Added
- **Manual Media Source Manager & Listener Health Chip (`MediaSourceManagerDialog`)**: Remove (`×`), reorder (Up/Down), restore hidden apps, and add any launchable app via searchable picker from both `MediaHubPopupActivity` and Settings → Media & Audio, alongside a 1-tap `Listener Connected` / `Reconnect Listener` status row.
- **Custom Theme Color Studio (`CustomThemeEditorDialog`) & Wallpaper Chameleon Mode (`WallpaperChameleonExtractor`)**: 7-role HSL + swatch + `#RRGGBB` hex editor with live widget + popup preview, live WCAG AA contrast badge, 1-tap Auto-Fix Contrast, optional Style Preset saving, and `WallpaperManager.getWallpaperColors(FLAG_SYSTEM)` extraction.
- **Live 60 fps Animated Audio Visualizer (`AudioVisualizerBar`)**: 16-bar harmonic spectrum visualizer in `MediaHubPopupActivity` tinted with album/theme accent gradient.
- **Smart Decks (`SmartDeckProfileEntity`, `SmartDeckEngine`, Room v3 `MIGRATION_2_3`)**: Context-aware auto-switching profiles triggered by Time Windows, Bluetooth Audio (`AudioManager.registerAudioDeviceCallback`), and Desktop / External Display mode, controllable from `WidgetsHubScreen` and `CommandPaletteActivity`.
- **3rd-Party Android Widget Hosting (`ThirdPartyWidgetHostManager`, `ExternalAppWidgetHostPanel`)**: Live `AppWidgetHost` (`HOST_ID = 0x5241494E`) embedding 3rd-party Android widgets inside Smart Folder popup decks via `+ Embed 3rd-Party Widget` with automatic uninstall/rebind fallback.
- **Interactive Server & Smart-Home Webhook Tiles (`WidgetModuleType.WEBHOOK`, `WebhookGlanceTile`, `WebhookHttpExecutor`, `TriggerWebhookActionCallback`)**: 16th modular card supporting `GET`/`POST` webhooks, locally-stored masked auth headers, 6 s `Dispatchers.IO` execution, periodic health pings, and live status badges.
- **Stacked Multi-Page Widget Slots (`CycleStackedTileActionCallback`)**: Stack up to 3 cards in a single grid slot and tap the corner dot-indicator pill on the home screen to cycle modules in place.
- **Deterministic Unit Test Suites**: Added `ThemeContrastAuditTest`, `MediaEngineStateTest`, `PinningAndStackingTest`, `WebhookConfigCodecTest`, and `MIGRATION_2_3` verification.

## [0.2.0] - 2026-12-01 (`rev_01`)
### Added
- **Live Media Engine Overhaul**:
  - `RainDroidGlanceWidget` reads `WidgetSyncCoordinator.KEY_SYNC_REVISION` and collects live `mediaPlaybackController.state`, `sleepTimerManager.state`, and `preferencesRepository.preferencesFlow` inside `provideContent`.
  - Persistent global and per-source last-played track metadata (`MediaPersistenceCodec`) and disk-cached downsampled cover art (`LiveMediaArtworkCache`).
  - Floating Media Hub (`MediaHubPopupActivity`) with Seekbar, `STREAM_MUSIC` Volume slider, Audio Output switcher, Sleep Timer, and Skip Interval controls.
- **True Proportional 2D Grid Engine (`GridGeometryCalculator`)**: Pixel-identical sibling heights and zero dead space when widgets stretch vertically.
- **Direct-Manipulation Canvas Editor & 15-Card Catalog**: Draggable edge/corner resize handles, snap ghost, Visual Card Gallery Sheet, and 3-tab inspector.
- **Automatic Placement Picker, Custom Widget Library & Graphical Widget Browser**: Room v2 `SavedWidgetDesignEntity`, `MIGRATION_1_2`, and 6 curated `BuiltInWidgetTemplates`.

## [0.1.0] - 2026-12-01
### Added
- Initial Rainmeter-inspired Skin Engine, 60 custom vector icons (`ic_rd_*.xml`), Jetpack Glance `1.2.0` widget suite, Media & Notification listener, Floating Smart Folders (`DeckPopupActivity`), Spotlight Command Palette (`CommandPaletteActivity`), and 5-domain Settings taxonomy.
