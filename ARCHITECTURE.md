# RainDroid Architecture & Engineering Invariants (`v2.5.0`)

> Living architectural specification for **RainDroid** (`com.raindroid.app`, `versionCode = 10`, `versionName = "2.5.0"`), an Android 17 (`compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`) single-widget Rainmeter-inspired home-screen Dashboard & instant Glance-to-Popup HUD, Media Engine, `AppWidgetHost` Smart Folder deck, Webhook automation dashboard, and Spotlight assistant.

---

## 1. Core Architectural Pillars

1. **Single Canonical Dashboard Widget, Live Resize Reconciliation & Canonical Refresh (`widget/`)**
   - **Single Provider Invariant (`FullDeckReceiver`)**: RainDroid exposes **one** resizable home-screen widget (`RainDroid Dashboard`) backed by a single canonical config (`WidgetConfigRepository.DASHBOARD_WIDGET_ID = 0`). Removing and re-adding the widget never loses user configuration, and every Studio edit auto-saves (~250ms debounce) and refreshes all placed instances immediately.
   - **Canonical Media & Action Refresh Invariant (`WidgetSyncCoordinator`, `WidgetActions`)**: Because the canonical dashboard config is stored under `DASHBOARD_WIDGET_ID = 0`, `refreshMediaWidgetsNow()` checks whether the canonical dashboard (or any legacy per-ID config) contains a `MEDIA` tile and refreshes **all placed OS widget instances** when true—never filtering OS `appWidgetId`s against `setOf(0)`. Similarly, config-mutating `ActionCallback`s (`TriggerWebhook`, `CycleStackedTile`, `CycleWidgetPage`) resolve `DASHBOARD_WIDGET_ID` first before falling back to `appWidgetId`.
   - **Live Resize Reconciliation (`WidgetReceivers`, `RainDroidGlanceWidget.resolveEffectiveWidgetSize`)**: `BaseRainDroidWidgetReceiver.onAppWidgetOptionsChanged` triggers an immediate `widgetSyncCoordinator.requestImmediateWidgetRefresh(appWidgetId, "widget_resized")` so launchers like Samsung One UI never stall on stale `RemoteViews`. `RainDroidWidgetBody` reconciles `LocalSize.current` against `AppWidgetManager.getAppWidgetOptions(appWidgetId)` (`OPTION_APPWIDGET_MIN_WIDTH` / `OPTION_APPWIDGET_MAX_HEIGHT` in portrait, `OPTION_APPWIDGET_MAX_WIDTH` / `OPTION_APPWIDGET_MIN_HEIGHT` in landscape) so cards expand edge-to-edge with zero bottom dead space.
   - **Synchronous In-Memory Cache (`WidgetConfigRepository.getCachedDashboardConfig`)**: Populated on load, save, and Flow observation so all 4 popup Activities resolve the tapped card's `ResolvedCardAppearance` synchronously on Frame 1 with zero Room-load theme flash.
   - **Direct `PendingIntent.getActivity` Launch Invariant (`WidgetDirectIntents`)**: All Activity-launching widget taps across all 16 tile modules pass `(appWidgetId, tileId)` directly via `actionStartActivity(intent)` when `appContext != null` (falling back to `actionRunCallback` in pure JVM Glance tests).
   - **Awaited State-Mutation Refresh Invariant (`WidgetActions`, `WidgetSyncCoordinator`)**: Every state-mutating Glance `ActionCallback.onAction` **must** `await` widget refresh before returning.
   - **BANNED ANTI-PATTERN — Filtering OS `appWidgetId` Against `DASHBOARD_WIDGET_ID = 0`**, **Fire-and-Forget Refresh Inside `ActionCallback`**, and **Periodic Media Polling Ticker**.

2. **Unified Continuous Dynamic Scaling Across All 16 Cards (`TileSizeClass.kt`, `widget/modules/`)**
   - **Continuous `TileMetrics` Engine**: Every single one of the 16 Glance tile modules receives `sizeClass: TileSizeClass` and derives typography, icon/button/gauge sizes, forecast day count (3–5 days), and list row budgets from `TileMetrics` (`scaleFactor`, `widthScale`, `heightScale`, `scaledSp`, `scaledDp`, `fitDockTileSizeDp`, `fitForecastDays`, `maxListRows`).
   - **Standout Quick Dock — Floating Glass Launch Shelf (`FolderGlanceTile`)**: Renders a raised inner frosted glass tray with large adaptive app tiles (`48–68dp` scaled to card size, crisp `96px` hoisted bitmaps) evenly distributed across the full width with zero trailing empty spacers, plus a dedicated accent-tinted **Dock · +N** action pill on the right when overflow or nested widgets exist.
   - **Full-Bleed Search (`CommandPillTile`)**: Stretches edge-to-edge (`.defaultWeight()` / `.fillMaxWidth()`) with dynamic height/icon/font scaling and a subtle right-side `⌘` quick badge when wide (or scaled direct dock apps when configured).
   - **Artwork-Forward Full-Card-Tap Media Hero (`MediaGlanceTile`)**: Wires `onClick = openMediaHubAction` directly onto `RainGlanceTileContainer` so tapping anywhere outside the scaled **Prev · Play/Pause · Next** transport buttons opens Media Hub; downsampled album art (`<= 192px`, `RGB_565`) with a bottom-weighted vertical gradient scrim and edge-to-edge progress bar.
   - **BANNED ANTI-PATTERN — Unscaled Hardcoded Tile Dimensions** or **Child `fillMaxSize()` / `fillMaxWidth()` Overwrite** onto caller-supplied modifiers in `RainGlanceTileContainer` or `*GlanceTile`.

3. **Strict 1:1 Glance-Parity Styling & Card-Matched Zero-Flash Popups (`core/design/`, `ui/popup/`)**
   - **Glance-Native Primitives Only**: Studio UI and built-in themes exclusively expose primitives rendered identically by Jetpack Glance and Compose: `SurfaceStyle.glanceSupported` (`FRAMELESS`, `FROSTED_GLASS`, `SOLID_CARD`), `FontFamilyChoice.glanceSupported` (`SANS`, `MONO`, `SERIF`), binary `0dp / 1dp` specular rim, and `0sp` letter spacing.
   - **Real App Icons in Quick Dock Popup (`DeckPopupActivity`)**: `PopupLaunchTile` renders real `PackageManager` launcher icons (`WidgetBitmapMemory.renderAppIconBitmap` cached via `remember(packageName)`) at `44.dp` with graceful vector fallback for uninstalled apps and shortcuts.
   - **Card-Matched Zero-Flash Popups (`RainPopupShell`)**: All 4 popups (`CardDetailPopupActivity`, `MediaHubPopupActivity`, `DeckPopupActivity`, `CommandPaletteActivity`) mirror the tapped card's `ResolvedCardAppearance` with a **90% surface opacity readability floor** for `FRAMELESS`/translucent cards and a **120ms scale+fade pop-in** (`0.95f -> 1f`).

4. **App Home = Live-Preview Dashboard Studio & Hybrid Direct Manipulation (`ui/MainActivity.kt`, `ui/canvas/`)**
   - Opening RainDroid launches straight into the pinned Live-Preview Canvas + modular 3-tab workbench (`StudioWorkbench.kt`, `StudioLayoutTab.kt`, `StudioThemeTab.kt`, `StudioCardTab.kt`, `StudioCardResizeControls.kt`, `CanvasResizeOverlay.kt`, each `<= 300` lines) with 250ms debounced auto-save and top-bar **Pin Widget** CTA.
   - **Unclipped 4-Edge + Corner Resize Overlay & Downward Collision Push (`CanvasResizeOverlay.kt`, `WidgetGridModels.kt`)**: Resize handles render as a `zIndex(4f)` sibling overlay inside the full grid `Box` with `44.dp` unclipped hit targets, paired with 1-tap size presets and Width/Height `− / +` steppers.
   - **BANNED ANTI-PATTERN — Positional `resizeTile(...)` Calls & Clipped Child Resize Handles**.

5. **Versioning & Repo Hygiene (`app/build.gradle.kts`)**
   - **Mandatory Version Increment Rule**: Every user-installable revision increments `versionCode` (currently `10`) and `versionName` (`"2.5.0"`) in `app/build.gradle.kts`.
   - Build outputs (`*.apk`) and `*_modifications_rev_*.md` are gitignored; `gradle/gradle-daemon-jvm.properties` pins `toolchainVersion=21`; `warningsAsErrors = true` is enforced on `lintDebug`.
