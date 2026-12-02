# RainDroid Architecture & Engineering Invariants

> Living architectural specification for **RainDroid** (`com.raindroid.app`), an Android 17 (`compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`) Rainmeter-inspired widget-first HUD canvas, floating Smart Folder deck, live Media Hub, and device assistant.

---

## 1. Core Architectural Pillars

1. **Rainmeter-Inspired Skin Engine (`core/design/`)**
   - Supports five surface styles via `SurfaceStyle` (all UI labels read `.displayName`, never `.name.replace("_", " ")`):
     - `FRAMELESS`: `0%` fill and `0dp` border with crisp contrast shadows so clocks, gauges, weather, media, and docks float seamlessly over the user's wallpaper.
     - `FROSTED_GLASS`: Translucent tinted fill (`40%–82%` alpha) with a `1dp` specular rim border.
     - `SOLID_CARD`: High-legibility opaque or near-opaque card surface.
     - `GRADIENT`: Two-stop linear gradient container/tile surface.
     - `IMAGE_BACKDROP`: User-cropped image backdrop with adjustable scrim opacity.
   - Composable visual meters via `MeterStyle`: `LINEAR_BAR`, `CIRCULAR_GAUGE` (pre-rendered downsampled Glance-safe `Bitmap`), `SEGMENTED_PILL`, and `TEXT_ONLY`.
   - Every tile on a widget canvas can independently override visual tokens through `CardStyleOverride`.
   - Ships with 5 curated Rainmeter-inspired starter Skin Packs (`BuiltInSkinPacks`), 6 curated visual widget templates (`BuiltInWidgetTemplates`), and portable single-skin `.rainskin.json` export/import (`BackupSerializerV2`, surfaced cleanly in Settings -> Backup & System).

2. **True Proportional 2D Grid Engine (`widget/GridGeometryCalculator.kt`)**
   - Shared geometry engine consumed by both Compose (`InteractiveGridCanvas`, `CanvasMiniaturePreview`) and Jetpack Glance (`RainDroidGlanceWidget`).
   - Computes exact proportional row heights from the live widget bounds (`LocalSize.current.height`) so **every sibling card in a row has pixel-identical height** (`fillMaxSize()` inside `RainGlanceTileContainer`) and **zero dead space** appears at the bottom when a widget is stretched vertically on the home screen.
   - Supports arbitrary 2D `rowSpan` / `colSpan` cards via horizontal row bands + stacked column groups while staying strictly within Jetpack Glance's RemoteViews depth limit (`<= 10`).

3. **15-Card Modular Catalog (`WidgetModuleType`)**
   - Grouped by `ModuleCategory` (`TIME_WEATHER`, `MEDIA_AUDIO`, `PRODUCTIVITY`, `SYSTEM_DOCK`):
     - *Time & Weather*: `CLOCK`, `ANALOG_CLOCK`, `WEATHER`, `COUNTDOWN`, `FOCUS_TIMER`
     - *Media & Audio*: `MEDIA`
     - *Productivity*: `CALENDAR`, `NOTIFICATIONS`, `NOTES`, `CUSTOM_BANNER`
     - *System & Dock*: `TELEMETRY`, `BATTERY_DETAIL`, `SMART_FOLDER`, `QUICK_DOCK`, `COMMAND_PILL`
   - Typed per-tile JSON payloads (`CountdownTileConfig`, `CustomBannerTileConfig`) encoded/decoded via `TileConfigCodec`.

4. **Custom Vector Icon Registry (`RainDroidIcons` + `res/drawable/ic_rd_*.xml`)**
   - All icons across Compose and Jetpack Glance are rendered from `24dp × 24dp`, `1.75dp` stroke custom Android Vector Drawables mapped centrally in `RainDroidIcons.kt`.
   - **Strict Ban**: Raw Unicode emojis (`⚙`, `📁`, `📂`, `⏮`, `▶`, `⏸`, `⏭`, `☑`, `☐`, `☀`, `🌧`) are banned anywhere in Kotlin UI or Glance widget code.

5. **Play-Store-Grade Direct-Manipulation Canvas Editor & Graphical Widget Browser**
   - **Widgets Hub (`WidgetsHubScreen`)**: Graphical Visual Widget Browser rendering live `CanvasMiniaturePreview` thumbnails across three sections—**My Custom Widgets**, **Active on Home Screen**, and **Pre-Made Templates**—with `+ New Widget` primary CTA and zero raw `#appWidgetId` or `.rainskin.json` clutter on the landing screen.
   - **Automatic Placement Picker (`WidgetCanvasActivity`)**: `configuration_optional` is explicitly omitted from all `res/xml/widget_info_*.xml` files (`android:widgetFeatures="reconfigurable"`). Placing any new widget opens the Placement Picker (**My Saved Widgets** | **Pre-Made Templates** | **Start Blank**) with 1-tap `Use Widget` or `Customize`.
   - **Direct-Manipulation Canvas (`InteractiveGridCanvas` + `AddCardGallerySheet` + `StyleStudioSheet`)**:
     - Clean `56dp` Top Bar (Back, tappable widget name pill, Wallpaper cycler, Save).
     - Full-bleed live-data canvas with home-screen-style draggable edge & corner resize handles (`detectDragGestures`), drag-to-move snap ghost with live `colSpan×rowSpan` badge, interactive empty `+` grid cells, and `+ Add Row` / `Trim Row` footer.
     - Floating contextual toolbar (`Style`, `Edit Data`, `Duplicate`, `Delete`), pinned floating bottom dock (`+ Add Card`, `Widget Skin`, `Grid`, `Save to Library`), 15-card Visual Gallery Sheet, and compact 3-tab inspector (`Surface`, `Type & Meter`, `Card Data`)—zero `Width -/+`, `Height -/+`, or `Row Up/Down` form buttons.
   - **Shared UI Primitives (`core/ui/`)** & **5-Domain Settings Taxonomy**: Unchanged strict separation across (1) Appearance & Skin Studio, (2) Media & Audio (+ Active Session Inspector), (3) Clock, Weather & Calendar, (4) Notifications & Privacy, (5) Backup, Permissions & System (including JSON v2 full backup & `.rainskin.json` packages).

---

## 2. Database Schema (Room 3, `version = 2`)

Room 3 (`RainDroidDatabase`, `version = 2`, `exportSchema = true`) with non-destructive `suspend` `MIGRATION_1_2`:
- `widget_configs` (`WidgetConfigEntity`): Placed home-screen widget configurations.
- `saved_widget_designs` (`SavedWidgetDesignEntity`, added in v2): User's reusable custom widget library surfaced in both the Graphical Widget Browser and the Automatic Placement Picker.
- `style_presets` (`StylePresetEntity`): Custom imported/saved RainSkin presets.
- `smart_folders` (`SmartFolderEntity`) & `deck_folder_items` (`DeckFolderItemEntity`): Polymorphic Smart Folder schema (`APP`, `SHORTCUT`, `INTERNAL_WIDGET`, and reserved `EXTERNAL_APPWIDGET_HOOK` for Rev 02 `AppWidgetHost`).
- `pinned_notes` (`PinnedNoteEntity`): Interactive notes & on-widget toggleable checklists.

---

## 3. Critical Platform & Safety Invariants

### 3.1 Live Media Engine & Floating Media Hub (`media/` + `ui/popup/MediaHubPopupActivity.kt`)
- `RainNotificationListenerService` **MUST** declare `android:exported="true"` and `android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"` in `AndroidManifest.xml`.
- Register `MediaSessionManager.OnActiveSessionsChangedListener` and `MediaController.Callback` explicitly on `Handler(Looper.getMainLooper())`.
- **Instant Live Sync**:
  - `onNotificationPosted` / `onNotificationRemoved` and external media broadcasts (`com.android.music.*`, `com.spotify.music.*`) trigger `refreshActiveSessions()`.
  - `MediaPlaybackController` applies optimistic Play/Pause updates and schedules a `300ms` post-command session re-query (`RainNotificationListenerService.schedulePostCommandSync(300L)`).
  - Inside `RainDroidGlanceWidget.provideContent`, the widget **MUST** read `WidgetSyncCoordinator.KEY_SYNC_REVISION` from Glance state AND observe `mediaPlaybackController.state.collectAsState()` + `sleepTimerManager.state.collectAsState()` + `preferencesRepository.preferencesFlow.collectAsState()` so track/playback changes recompose and push fresh `RemoteViews` immediately.
- **Persistent Last-Played State & Disk Artwork Cache**:
  - `AppPreferencesRepository` persists both the global last-played track (`lastMediaTrackJson`) and per-source last-played tracks (`lastTrackBySourceJson`) via `MediaPersistenceCodec`.
  - `LiveMediaArtworkCache` persists downsampled album artwork PNGs under `filesDir/media_artwork_cache/` and restores them on cold start and source switch so media widgets never reset to blank after idle or reboot.
- **Media Card Actions & Floating Media Hub**:
  - Artwork + Title/Artist tap launches the active/last-played media app via zero-arg `OpenActiveMediaAppActionCallback`.
  - Source Pill tap opens `MediaHubPopupActivity` (`Theme.RainDroid.TranslucentOverlay`, `excludeFromRecents="true"`, `noHistory="true"`) via zero-arg `OpenMediaHubActionCallback`, presenting Now Playing + scrubbable Seekbar, Installed Media Sources Grid (`InstalledMediaAppScanner`) with live Playing/Paused indicator dots, real-time `STREAM_MUSIC` Volume slider + Mute + Audio Output switcher, Sleep Timer chips, and Skip Interval chips.

### 3.2 Android 17 (`targetSdk = 37`) & Jetpack Glance `1.2.0` Invariants
- **Zero-Arg `ActionCallback`s**: Every `ActionCallback` subclass (16 total) MUST have a public no-arg constructor and receive parameters solely via `ActionParameters.Key`. ProGuard keep rules protect all `ActionCallback` subclasses.
- **Bitmap Memory Cap**: Downsample app icons to `<= 96px`, circular arc gauges & analog clock dials to `<= 128px`, and album art / soft backdrops to `<= 192px`. Hoist shared bitmap decodes **before** `provideContent` so `SizeMode.Exact` deduplicates bitmaps across orientations.
- **Composition Error Fallback**: `RainDroidGlanceWidget.onCompositionError` pushes a zero-bitmap text-only `RemoteViews` fallback so widgets never freeze on "Can't load widget".
- **Explicit App-Scoped Redraws**: Every `updateAppWidgetState` call MUST be followed by `RainDroidGlanceWidget().update(context, glanceId)` inside `WidgetSyncCoordinator` (application-scoped coroutine, debounced).
- **No Foreground Services from Broadcasts**: Never call `startForegroundService()` from `AppWidgetProvider` or `ActionCallback`; use `WorkManager` (`WidgetPeriodicSyncWorker`).

### 3.3 Input, Memory & Network Discipline
- **Keyboard Safety**: Global `Ctrl+K` opens Command Palette and `Esc` dismisses dialogs/overlays. Never bind bare character keys (such as `Key.Slash`) globally where a text input may hold focus.
- **Single-Pass App Scan**: `AppLauncherRepository.loadInstalledApps()` caches installed packages in memory and passes that set directly to `cleanupUninstalledApps(installedPackages)`—never truncating app lists with `.take(40)`.
- **Typed Weather Errors**: `WeatherRepository` returns `WeatherResult.Success` or `WeatherResult.Error(reason, cachedFallback)` and never hides errors via `.getOrNull()`.
- **Adaptive Widget Columns**: Folder and tile grids compute column count dynamically from `LocalSize.current.width`—never hardcoding `chunked(4)`.

---

## 4. Banned Anti-Patterns (Enforced by CI & Phase Audits)

| Anti-Pattern | Enforcement Rule |
| :--- | :--- |
| Raw Unicode emojis in Kotlin code | `grep -rn '[⚙📁📂⏮▶⏸⏭☑☐☀🌧]' app/src/main/java/` -> 0 matches |
| Non-exported `NotificationListenerService` | `android:exported="true"` required in `AndroidManifest.xml` |
| `configuration_optional` in widget XML | `grep -rn 'configuration_optional' app/src/main/res/xml/` -> 0 matches |
| Form resize buttons in Canvas Editor | `grep -rn 'Width -\|Width +\|Height -\|Height +\|Row Up\|Row Down' .../ui/canvas/` -> 0 matches |
| Raw `.name.replace("_"` enum labels in UI | `grep -rn '\.name\.replace("_"' app/src/main/java/com/raindroid/app/ui/` -> 0 matches |
| `startForegroundService` inside `widget/` | `grep -rn 'startForegroundService' .../widget/` -> 0 matches |
| Silent weather failures via `getOrNull()` | `grep -rn 'getOrNull()' .../WeatherRepository.kt` -> 0 matches |
| Hardcoded `chunked(4)` in widget grids | `grep -rn 'chunked(4)' .../widget/` -> 0 matches |
| Bare `Key.Slash` global interception | 0 matches in `MainActivity.kt` |
| Truncated `.take(40)` app lists | 0 matches in `ui/` |
| Raw `#appWidgetId` leaks in UI titles | 0 matches in `WidgetsHubScreen.kt` & `WidgetCanvasActivity.kt` |
| `ActionCallback` with constructor args | All `ActionCallback` implementations have public zero-arg constructors |
