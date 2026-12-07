# RainDroid Architecture & Engineering Invariants (`v2.1.0`)

> Living architectural specification for **RainDroid** (`com.raindroid.app`), an Android 17 (`compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`) Rainmeter-inspired Glance-to-Popup HUD canvas, Media Engine, Smart Decks auto-switcher, `AppWidgetHost` Smart Folder deck, Webhook automation dashboard, and Spotlight assistant.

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
   - **Native Live Clock**: `ClockGlanceTile` uses `AndroidRemoteViews` with `R.layout.glance_digital_clock` (`<TextClock>`) so time updates every minute natively without waking WorkManager.

3. **Glance-to-Popup HUD Contract (`ui/popup/`)**
   - Home-screen Glance cards stay minimal and scannable.
   - `MediaGlanceTile` is a pure HUD card (artwork, title, artist, source badge, playing state); tapping anywhere opens `MediaHubPopupActivity`.
   - `CardDetailPopupActivity` is the unified translucent popup host (using `AnchorPositionMath` + widget theme tokens) for `CLOCK` / `ANALOG_CLOCK` (live clock, Stopwatch, Quick Timer, Open Clock), `CALENDAR` (interactive monthly grid + Open Calendar), `WEATHER` (current + 5-day Open-Meteo forecast + Refresh), `TELEMETRY` / `BATTERY_DETAIL` (live stats + Battery Settings), `NOTES` (interactive checklist + quick-add), and `NOTIFICATIONS` (tappable app-launching list + listener status).
   - `OpenClockAppActionCallback` and `OpenCalendarAppActionCallback` use `ContentUris.appendId(..., System.currentTimeMillis())` and `<queries>` declarations in `AndroidManifest.xml` for reliable native app launches.

4. **Sparse-Grid Smart Folders (`data/db/`, `data/repo/`, `ui/popup/`, `ui/studio/`)**
   - Room 3 database (`version = 4`, `RainDroidDatabase`) stores `gridSlot: Int` (`-1` = auto-assign) on `DeckFolderItemEntity` (`MIGRATION_3_4`).
   - `FolderGridLayoutReducer` maps folder items onto a sparse 2D grid (`List<DeckFolderItemEntity?>`) supporting empty spaces (`null` cells) and 1-tap swap/move (`moveItemToSlot`).
   - `DeckPopupActivity` renders empty slots as `Spacer(Modifier.weight(1f))`, preserving custom user-arranged layouts.

5. **Canvas Editor Lifecycle & Repo Hygiene (`ui/canvas/`, `gradle/`)**
   - `WidgetCanvasActivity` preserves in-progress edits across rotation/unfolding (`rememberSaveable`), guards unsaved changes with a `BackHandler` confirmation dialog, and offers **Save & Pin** for unpinned designs.
   - `BaseRainDroidWidgetReceiver.onUpdate` uses `goAsync()` when applying `PinWidgetConfirmedReceiver.tryApplyPendingPinDesign`.
   - Build outputs (`*.apk`) and `*_modifications_rev_*.md` are gitignored; `gradle/gradle-daemon-jvm.properties` pins `toolchainVersion=21`.
