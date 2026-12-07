# RainDroid Architecture & Engineering Invariants (`v2.1.0`)

> Living architectural specification for **RainDroid** (`com.raindroid.app`, `versionCode = 5`, `versionName = "2.1.0"`), an Android 17 (`compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`) Rainmeter-inspired Glance-to-Popup HUD canvas, Quick Dock launcher, Media Engine, Smart Decks auto-switcher, `AppWidgetHost` Smart Folder deck, Webhook automation dashboard, and Spotlight assistant.

---

## 1. Core Architectural Pillars

1. **Reactive Glance Engine & Per-Receiver Subclasses (`widget/`)**
   - **Per-Receiver `GlanceAppWidget` Subclasses**: `FullDeckReceiver`, `ModularGridReceiver`, `SmartFolderTileReceiver`, and `CommandPillReceiver` each bind their own dedicated subclass (`FullDeckGlanceWidget`, `ModularGridGlanceWidget`, `SmartFolderGlanceWidget`, `CommandPillGlanceWidget` extending `open class RainDroidGlanceWidget`) so `GlanceAppWidgetManager` never suffers class-key collisions across receivers.
   - **Reactive `provideContent` Invariant**: `RainDroidGlanceWidget.provideGlance` observes `widgetConfigRepository.observeConfig(appWidgetId)` (`WidgetConfigDao.observeById`), `appLauncherRepository.foldersFlow`, `appLauncherRepository.allItemsFlow`, `notesRepository.notesFlow`, `mediaPlaybackController.state`, `sleepTimerManager.state`, `preferencesRepository.preferencesFlow`, and `KEY_SYNC_REVISION` **inside `provideContent`**. Never freeze Room config or live repository state in a one-shot snapshot outside `provideContent`, or active Glance sessions (~45 s) will ignore layout saves, page flips, and permission changes.
   - **Serialized Per-Widget Sync (`WidgetSyncCoordinator`)**: Resolves placed widget IDs via `AppWidgetManager.getAppWidgetIds(...)` across all 4 receivers, serializes redraws per `appWidgetId` with a `Mutex` so rapid bursts coalesce cleanly, and exposes `suspend fun refreshWidgetNow(appWidgetId, reason)` for `WidgetCanvasActivity.performSave()` to await before finishing.
   - **BANNED ANTI-PATTERN — Periodic Media Polling Ticker**: `RainNotificationListenerService` must **not** run a 10-second `progressTicker` loop while media is playing. `MediaGlanceTile` displays metadata and Play/Pause state (not ticking seconds); a 10-second ticker needlessly resets Glance's 45-second session timer and burns IPC/battery.

2. **True Proportional 2D Grid Engine, Slot Size Tiers & Glass Rim Chrome (`widget/`)**
   - `GridGeometryCalculator` drives both Compose (`InteractiveGridCanvas`, `CanvasMiniaturePreview`) and Jetpack Glance (`RainDroidGlanceWidget`). When a widget contains any stacked slot (`GridLayoutReducer.maxStackDepth(spec) > 1`), `RainDroidGlanceWidget` reserves a fixed bottom pager dock (`48.dp`) **before** passing the remaining height to `computeGlanceGrid`.
   - **Responsive `TileSizeClass`**: Every tile receives its exact computed `(slotWidthDp, slotHeightDp)` mapped to `TileHeightTier` (`COMPACT < 72dp`, `STANDARD 72–128dp`, `TALL > 128dp`) × `TileWidthTier` (`NARROW < 150dp`, `MEDIUM 150–260dp`, `WIDE > 260dp`).
   - **User Data Toggles Always Win**: `TileSizeClass` only caps visual capacity so cards never clip on resize — it **never** overrides explicit user Data toggles (e.g., `WeatherTileConfig.showForecast = false` always hides the 3-day forecast even in `TALL` slots).
   - **Theme-Aware 1dp Glass Rim (`RainGlanceTileContainer`)**: Non-frameless cards wrap their inner surface in a fixed-size outer `Box` (`1.dp` padding, themed translucent `borderArgb` rim) around an inner `Column` (`GlanceModifier.fillMaxSize()`, themed `backgroundArgb`). Zero extra bitmaps; 100% themeable across all Skin Packs, Custom Theme Studio, Wallpaper Chameleon, Album Adaptive, and Frameless mode.
   - **BANNED ANTI-PATTERN — Child `fillMaxSize()` / `fillMaxWidth()` Overwrite**: `RainGlanceTileContainer` and all `*GlanceTile` root composables **must never** chain `.fillMaxSize()` or `.fillMaxWidth()` onto the caller-supplied `modifier`. Only inner children inside a fixed-size `Box` may use `fillMaxSize()`.

3. **Single Global Bottom Page Switcher & `ViewFlipper` Transitions (`widget/`)**
   - `GridCanvasSpec` stores `activePageIndex: Int = 0` and `lastPageDirection: Int = 1` (backward-compatible JSON defaults).
   - `GridLayoutReducer.cycleWidgetPage(spec, delta)` wraps `activePageIndex` across `0 until maxStackDepth(spec)` and records `lastPageDirection` (`+1` or `-1`).
   - Each tile resolves its active module via `GridTileSpec.effectiveModuleTypeForPage(pageIndex)` using **clamping** (`pageIndex.coerceIn(0, stack.lastIndex)`) so shorter stacks hold steady on their last card while deeper stacks advance, and non-stacked cards stay anchored in place.
   - Stacked slots render inside directional XML `ViewFlipper` layouts (`glance_stacked_flipper_next.xml` / `glance_stacked_flipper_prev.xml` via `AndroidRemoteViews`) with smooth slide-in/slide-out animations; non-stacked slots render directly with zero animation overhead.
   - A single full-width bottom pager dock (`[ < ]   • •   [ > ]`, `44×34 dp` arrow targets) replaces per-card arrows and auto-hides when `maxStackDepth <= 1`.

4. **Refined Quick Dock (`SMART_FOLDER`) & Glance-to-Popup Cohesion (`widget/modules/`, `ui/popup/`)**
   - `QuickDockCardStyle.LAUNCHER_STRIP` (Option A) renders a top row of direct-launch app icon tiles above a full-width horizontal **`Open Dock`** button (tinted rounded folder icon badge + `"Open Dock"` + right chevron `>`, zero `"+N more"` clutter) when `sizeClass.heightTier == TileHeightTier.TALL`, automatically collapsing to the single-row **`Open Dock`** button in `COMPACT`/`STANDARD` slots so icons never squish.
   - `MediaGlanceTile` includes an inline circular accent **Play/Pause** button (`MediaTransportActionCallback`) on the right while tapping the artwork/title/pill opens `MediaHubPopupActivity`.
   - **Unified `RainPopupShell` (`ui/popup/RainPopupShell.kt`)**: All 4 floating overlays (`MediaHubPopupActivity`, `CardDetailPopupActivity`, `DeckPopupActivity`, `CommandPaletteActivity`) share a single frosted-glass shell (`24.dp` radius, `0.36f` scrim, `1.dp` hairline border, tinted rounded header icon badge, title, optional action slot, circular `X` close button).
   - `CalendarDetailPanel` triggers `widgetSyncCoordinator.requestRefresh("calendar_permission_granted", debounceMs = 0L)` immediately when `READ_CALENDAR` is granted.

5. **Versioning, Canvas Editor Lifecycle & Repo Hygiene (`app/build.gradle.kts`, `ui/canvas/`)**
   - **Mandatory Version Increment Rule**: Every user-installable revision must increment `versionCode` (currently `5`) and update `versionName` (`"2.1.0"`) in `app/build.gradle.kts` so Android Package Installer offers an in-place Update.
   - `WidgetCanvasActivity.performSave()` awaits `widgetSyncCoordinator.refreshWidgetNow(appWidgetId, "canvas_saved")` before closing so pinned widgets update immediately.
   - Build outputs (`*.apk`) and `*_modifications_rev_*.md` are gitignored; `gradle/gradle-daemon-jvm.properties` pins `toolchainVersion=21`; `warningsAsErrors = true` is enforced on `lintDebug`.
