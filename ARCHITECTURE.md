# RainDroid Architecture & Engineering Invariants (`v2.2.0`)

> Living architectural specification for **RainDroid** (`com.raindroid.app`), an Android 17 (`compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`) Rainmeter-inspired Glance-to-Popup HUD canvas, Quick Dock launcher, Media Engine, Smart Decks auto-switcher, `AppWidgetHost` Smart Folder deck, Webhook automation dashboard, and Spotlight assistant.

---

## 1. Core Architectural Pillars

1. **WCAG AA Theme & Rainmeter Skin Engine (`core/design/`)**
   - Five surface styles via `SurfaceStyle`: `FRAMELESS`, `FROSTED_GLASS`, `SOLID_CARD`, `GRADIENT`, `IMAGE_BACKDROP`.
   - Nine `ThemePresetId` modes including `FOLLOW_SYSTEM`, `OBSIDIAN_HUD`, `FROSTED_GLASS`, `EDITORIAL_MINIMAL`, `CYBER_TELEMETRY`, `STUDIO_PAPER`, `ALBUM_ADAPTIVE`, `WALLPAPER_CHAMELEON`, and `CUSTOM`.
   - **WCAG Contrast Contract (`ColorMath.auditThemePalette`)**: Enforces `>= 4.5:1` for primary ink pairs and `>= 3.5:1` (`>= 3.0:1` floor) for muted ink. Every translucent `Surface` explicitly sets `contentColor = MaterialTheme.colorScheme.onSurface`.
   - **Clean Card Defaults**: `CardStyleOverride.showHeader` defaults to `false`; `showSettingsGear` defaults to `false` across newly pinned/created widgets.

2. **True Proportional 2D Grid Engine & Glance Size Invariant (`widget/`)**
   - `GridGeometryCalculator` drives both Compose (`InteractiveGridCanvas`, `CanvasMiniaturePreview`) and Jetpack Glance (`RainDroidGlanceWidget`), computing exact `widthDp` and `heightDp` per slot (`GlanceModifier.width(slot.widthDp.dp).height(slot.heightDp.dp)`).
   - **BANNED ANTI-PATTERN — Child `fillMaxSize()` / `fillMaxWidth()` Overwrite**: `RainGlanceTileContainer` and all `*GlanceTile` root composables **must never** chain `.fillMaxSize()` or `.fillMaxWidth()` onto the passed `modifier`. In Glance `RemoteViews`, the last size modifier wins (`MATCH_PARENT`), which collapses sibling columns in a `Row` or stacked slots in a `Column` to `0 px`.
   - **Top-Aligned List Tiles**: `CalendarGlanceTile` and `NotesGlanceTile` explicitly pass `verticalAlignment = Alignment.Top` (`Arrangement.Top` in `InteractiveGridCanvas`) so agenda rows and checklists anchor cleanly at the top edge.
   - **Per-Card Config Codecs (`TileConfigCodec`)**: `WeatherTileConfig(showForecast)` controls whether the 3-day forecast strip renders on both Glance and Canvas preview; `QuickDockTileConfig(cardStyle, maxSlots)` controls Quick Dock layout (`LAUNCHER_STRIP` vs. `COMPACT_BUTTON`).
   - **Legacy Canvas JSON Migration**: `GridLayoutReducer.migrateLegacyCanvasJson` maps removed `"QUICK_DOCK"` enum values to `"SMART_FOLDER"` across all Room, draft, backup, and `.rainskin.json` decode sites.
   - **Native Live Clock**: `ClockGlanceTile` uses `AndroidRemoteViews` with `R.layout.glance_digital_clock` (`<TextClock>`) so time updates every minute natively without waking WorkManager.

3. **Stacked Multi-Page Widget Slots (`widget/`)**
   - Up to 3 modules can be stacked in a single `GridTileSpec` (`stackedModules`, `activeStackIndex`, `stackPagerStyle`).
   - **Dedicated Arrow Tap Targets**: `RainDroidGlanceWidget` renders separately clickable Prev (`-1`) and Next (`+1`) chevron buttons (`CycleStackedTileActionCallback` + `WidgetActionKeys.STACK_DELTA`) with indicator dots, configurable per card via `StackPagerStyle.CORNER_STACKED` (bottom-right arrows with dots underneath) or `StackPagerStyle.BOTTOM_INLINE` (bottom-center single-line `< • • >`).

4. **Unified Quick Dock & Ordered Smart Folder Popup (`ui/popup/`, `data/repo/`)**
   - `WidgetModuleType.SMART_FOLDER` (**Quick Dock**) is the single unified folder/launcher card (`QUICK_DOCK` removed). On the home-screen card, `LAUNCHER_STRIP` displays **only** `APP` and `SHORTCUT` items for 1-tap launching plus a dedicated right-edge **Dock** button to open `DeckPopupActivity`; `COMPACT_BUTTON` (or empty-apps fallback) displays a sleek full-card `"Open Dock"` launcher.
   - `DeckPopupSectionReducer.buildOrderedSections` groups folder items strictly by persisted `sortOrder`, coalescing consecutive `APP`/`SHORTCUT` entries into sparse grids (`FolderGridLayoutReducer`) while keeping `INTERNAL_WIDGET` and `EXTERNAL_APPWIDGET_HOOK` items at their exact vertical position.
   - Room 3 database (`version = 4`, `RainDroidDatabase`) stores `gridSlot: Int` (`-1` = auto-assign) on `DeckFolderItemEntity` (`MIGRATION_3_4`).

5. **Glance-to-Popup HUD Contract (`ui/popup/`)**
   - `MediaGlanceTile` is a pure HUD card; tapping anywhere opens `MediaHubPopupActivity`.
   - `CardDetailPopupActivity` is the unified translucent popup host for `CLOCK` / `ANALOG_CLOCK`, `CALENDAR`, `WEATHER`, `TELEMETRY` / `BATTERY_DETAIL`, `NOTES`, and `NOTIFICATIONS`.

6. **Canvas Editor Lifecycle & Repo Hygiene (`ui/canvas/`, `gradle/`)**
   - `WidgetCanvasActivity` preserves in-progress edits across rotation/unfolding (`rememberSaveable`), guards unsaved changes with a `BackHandler` confirmation dialog, and offers **Save & Pin** for unpinned designs.
   - Build outputs (`*.apk`) and `*_modifications_rev_*.md` are gitignored; `gradle/gradle-daemon-jvm.properties` pins `toolchainVersion=21`.
