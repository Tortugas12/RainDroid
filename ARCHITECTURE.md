# RainDroid Architecture & Engineering Invariants (`v2.3.0`)

> Living architectural specification for **RainDroid** (`com.raindroid.app`, `versionCode = 7`, `versionName = "2.3.0"`), an Android 17 (`compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`) Rainmeter-inspired Bento Launchpad & Glance-to-Popup HUD canvas, Media Engine, Smart Decks auto-switcher, `AppWidgetHost` Smart Folder deck, Webhook automation dashboard, and Spotlight assistant.

---

## 1. Core Architectural Pillars

1. **Direct-Intent Launches, Reactive Glance Engine & Awaited Mutations (`widget/`)**
   - **Direct `PendingIntent.getActivity` Launch Invariant (`WidgetDirectIntents`)**: All Activity-launching widget taps (Card Detail Popups, Media Hub, Command Palette, Smart Folder Deck, Widget Canvas, and direct-launch Dock apps) **must** use `actionStartActivity(intent)` when `appContext != null`, eliminating Broadcast → Coroutine → `startActivity` round-trip lag on One UI and Android 17. When `appContext == null` (pure JVM `runGlanceAppWidgetUnitTest`), `WidgetDirectIntents` falls back cleanly to `actionRunCallback<...>`.
   - **Per-Receiver `GlanceAppWidget` Subclasses**: `FullDeckReceiver`, `ModularGridReceiver`, `SmartFolderTileReceiver`, and `CommandPillReceiver` each bind their own dedicated subclass extending `open class RainDroidGlanceWidget` so `GlanceAppWidgetManager` never suffers class-key collisions.
   - **Reactive `provideContent` Invariant**: `RainDroidGlanceWidget.provideGlance` observes `widgetConfigRepository.observeConfig(appWidgetId)`, `appLauncherRepository.foldersFlow`, `appLauncherRepository.allItemsFlow`, `notesRepository.notesFlow`, `mediaPlaybackController.state`, `sleepTimerManager.state`, `preferencesRepository.preferencesFlow`, and `KEY_SYNC_REVISION` **inside `provideContent`**.
   - **Awaited State-Mutation Refresh Invariant (`WidgetActions`, `WidgetSyncCoordinator`)**: Every state-mutating Glance `ActionCallback.onAction` (Play/Pause, Prev/Next, volume step, sleep timer, checklist toggle, focus timer, webhook trigger, inline folder toggle) **must** `await` `refreshWidgetNow`, `refreshGlanceWidgetNow`, or `refreshMediaWidgetsNow` before returning.
   - **BANNED ANTI-PATTERN — Fire-and-Forget Refresh Inside `ActionCallback`** & **BANNED ANTI-PATTERN — Periodic Media Polling Ticker**.

2. **Continuous Dynamic Scaling (`TileMetrics`), Proportional 2D Grid & Specular Glass Chrome (`widget/`)**
   - `GridGeometryCalculator` drives both Compose (`InteractiveGridCanvas`, `CanvasMiniaturePreview`) and Jetpack Glance (`RainDroidGlanceWidget`) with full drag-to-rearrange and handle-to-resize support.
   - **Continuous `TileMetrics` Invariant (`TileSizeClass.kt`)**: Every Glance tile computes exact inner `(innerWidthDp, innerHeightDp, scaleFactor)` from its slot bounds to size typography, circular gauges (`fitGaugeSizeDp`), list row counts (`maxListRows`), dock icon slots (`fitDockIconCount`), and forecast visibility gates (`innerHeightDp >= 106f`) so content scales uniformly without clipping at any card size.
   - **User Data Toggles Always Win**: `TileMetrics` only caps visual density to prevent clipping—it never overrides explicit user Data toggles (e.g. `WeatherTileConfig.showForecast = false`).
   - **Top-Aligned Stream Cards**: `CalendarGlanceTile` and `NotificationsGlanceTile` always pass `verticalAlignment = Alignment.Top` when populated.
   - **Fixed-Size Dock Icons (No Single-Item Stretch)**: `CommandPillTile` and `FolderGlanceTile` render fixed-size square/squircle app icon slots (`36.dp`–`48.dp`) rather than `GlanceModifier.defaultWeight()`, preventing 1–2 icons from stretching awkwardly across wide cards.
   - **No Stacked-Slot Pager Invariant**: `RainDroidGlanceWidget` renders strictly `tile.moduleType` directly with zero bottom pager dock and zero `ViewFlipper` multi-child inflation. Legacy `stackedModules`/`activePageIndex` JSON fields remain default-valued in `GridTileSpec`/`GridCanvasSpec` solely for backward-compatible Room/backup deserialization.
   - **BANNED ANTI-PATTERN — Child `fillMaxSize()` / `fillMaxWidth()` Overwrite** onto caller-supplied modifiers in `RainGlanceTileContainer` or `*GlanceTile`.

3. **Bento Launchpad Defaults, 1-Screen Quick Setup & Unified Popups (`widget/modules/`, `ui/canvas/`, `ui/popup/`)**
   - **Bento Launchpad (`BuiltInWidgetTemplates.bentoLaunchpad`, `BuiltInSkinPacks.frostedGlassDeck`)**: Default floating frosted-glass layout (`SurfaceStyle.FRAMELESS` outer container, `SurfaceStyle.FROSTED_GLASS` cards): full-width `BENTO_STATUS_BAR`, 50/50 `CALENDAR` + `MEDIA` (with soft blurred album-art backdrop), and full-width `COMMAND_PILL` (Search pill + up to 4 pinned `PinnedDockApp` icons).
   - **1-Screen Quick Setup (`BentoQuickSetupSheet`)**: `WidgetCanvasActivity` provides a fast **Quick Setup** mode (preset selector, inline searchable 4-app Dock picker, skin pack & opacity controls) paired with a 1-tap toggle into **Layout Editor** (`InteractiveGridCanvas`) for drag/resize/rearrange.
   - **Unified `RainPopupShell` (`ui/popup/RainPopupShell.kt`)**: All 4 floating Compose overlays (`MediaHubPopupActivity`, `CardDetailPopupActivity`, `DeckPopupActivity`, `CommandPaletteActivity`) share one frosted-glass shell (`24.dp` radius, `0.36f` scrim, `1.dp` hairline border, tinted header icon badge, circular close button).

4. **Versioning & Repo Hygiene (`app/build.gradle.kts`)**
   - **Mandatory Version Increment Rule**: Every user-installable revision increments `versionCode` (currently `7`) and `versionName` (`"2.3.0"`) in `app/build.gradle.kts`.
   - Build outputs (`*.apk`) and `*_modifications_rev_*.md` are gitignored; `gradle/gradle-daemon-jvm.properties` pins `toolchainVersion=21`; `warningsAsErrors = true` is enforced on `lintDebug`.
