# RainDroid Architecture & Engineering Invariants (`v2.4.1`)

> Living architectural specification for **RainDroid** (`com.raindroid.app`, `versionCode = 9`, `versionName = "2.4.1"`), an Android 17 (`compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`) single-widget Rainmeter-inspired home-screen Dashboard & instant Glance-to-Popup HUD, Media Engine, `AppWidgetHost` Smart Folder deck, Webhook automation dashboard, and Spotlight assistant.

---

## 1. Core Architectural Pillars

1. **Single Canonical Dashboard Widget & Synchronous Theme Cache (`widget/`)**
   - **Single Provider Invariant (`FullDeckReceiver`)**: RainDroid exposes **one** resizable home-screen widget (`RainDroid Dashboard`) backed by a single canonical config (`WidgetConfigRepository.DASHBOARD_WIDGET_ID = 0`). Removing and re-adding the widget never loses user configuration, and every Studio edit auto-saves (~250ms debounce) and refreshes all placed instances immediately.
   - **Synchronous In-Memory Cache (`WidgetConfigRepository.getCachedDashboardConfig`)**: Populated on load, save, and Flow observation so all 4 popup Activities resolve the tapped card's `ResolvedCardAppearance` synchronously on Frame 1 with zero Room-load theme flash.
   - **Direct `PendingIntent.getActivity` Launch Invariant (`WidgetDirectIntents`)**: All Activity-launching widget taps pass `(appWidgetId, tileId)` directly via `actionStartActivity(intent)` when `appContext != null` (falling back to `actionRunCallback` in pure JVM Glance tests).
   - **Awaited State-Mutation Refresh Invariant (`WidgetActions`, `WidgetSyncCoordinator`)**: Every state-mutating Glance `ActionCallback.onAction` **must** `await` widget refresh before returning.
   - **BANNED ANTI-PATTERN — Fire-and-Forget Refresh Inside `ActionCallback`** & **BANNED ANTI-PATTERN — Periodic Media Polling Ticker**.

2. **Strict 1:1 Glance-Parity Styling & 2-Tier Editable Themes (`core/design/ThemeModels.kt`, `BuiltInSkinPacks.kt`)**
   - **Glance-Native Primitives Only**: Studio UI and built-in themes exclusively expose primitives rendered identically by Jetpack Glance and Compose: `SurfaceStyle.glanceSupported` (`FRAMELESS`, `FROSTED_GLASS`, `SOLID_CARD`), `FontFamilyChoice.glanceSupported` (`SANS`, `MONO`, `SERIF`), binary `0dp / 1dp` specular rim, and `0sp` letter spacing. Legacy `GRADIENT` / `IMAGE_BACKDROP` / `CONDENSED` enum entries remain `@Deprecated` solely for crash-free Room/Backup deserialization and normalize cleanly in `ColorMath.resolveCardAppearance`.
   - **Outer Frame vs. Default Card Surface Separation**: `containerSurfaceStyle` controls the outer widget frame, while `ThemeTokens.defaultCardSurfaceStyle` controls child cards. Floating-card presets set `containerSurfaceStyle = FRAMELESS` and `defaultCardSurfaceStyle = FROSTED_GLASS` with zero per-tile boilerplate overrides.
   - **Editable Pre-Made Themes + Reset to Default**: `ThemeTokens.baseSkinPackId` tracks the selected built-in theme so edits display a `"Modified"` badge and a 1-tap **"Reset to Default"** restores the factory pack. Applying a Skin Pack calls `GridLayoutReducer.clearAllCardVisualOverrides` so all cards snap cohesively; individual cards expose an opt-in collapsed **"Custom Look for This Card"** toggle with **Reset to Widget Theme** and **Apply Look to All Cards**.

3. **Artwork-Forward Media Hero, Adaptive 2D Quick Dock & Card-Matched Popups (`widget/modules/`, `ui/popup/`)**
   - **Artwork-Forward Media Hero (`MediaGlanceTile`, `WidgetBitmapMemory.renderSoftArtworkBackdrop`)**: Downsampled album art (`<= 192px`, `RGB_565`) with a smooth bottom-weighted vertical gradient scrim, full **Prev · Play/Pause · Next** controls on 2×2 and wide cards, and an edge-to-edge bottom progress bar.
   - **Adaptive 2D Quick Dock Grid (`FolderGlanceTile`)**: Computes responsive `(columns, rows)` from `TileMetrics` to fill width and height with evenly distributed fixed-size squircle app tiles (optional 1-line labels, stays populated at compact height) and a final-slot **`+N` / Deck** overflow tile when extra items or nested widgets exist.
   - **Card-Matched Zero-Flash Popups (`RainPopupShell`)**: All 4 popups (`CardDetailPopupActivity`, `MediaHubPopupActivity`, `DeckPopupActivity`, `CommandPaletteActivity`) mirror the tapped card's `ResolvedCardAppearance` (surface color, accent, text ink, 1dp specular rim, corner radius clamped `8–28dp`, and `Sans`/`Mono`/`Serif` font) with a **90% surface opacity readability floor** for `FRAMELESS`/translucent cards, disabling OS Activity slide transitions in favor of a snappy **120ms scale+fade pop-in** (`0.95f -> 1f`).
   - **BANNED ANTI-PATTERN — Child `fillMaxSize()` / `fillMaxWidth()` Overwrite** onto caller-supplied modifiers in `RainGlanceTileContainer` or `*GlanceTile`.

4. **App Home = Live-Preview Dashboard Studio & Hybrid Direct Manipulation (`ui/MainActivity.kt`, `ui/canvas/`)**
   - Opening RainDroid launches straight into the pinned Live-Preview Canvas + modular 3-tab workbench (`StudioWorkbench.kt`, `StudioLayoutTab.kt`, `StudioThemeTab.kt`, `StudioCardTab.kt`, `StudioCardResizeControls.kt`, `CanvasResizeOverlay.kt`, each `<= 300` lines) with 250ms debounced auto-save, top-bar **Pin Widget** CTA, and inline **+ New Folder** + app picker inside `StudioCardTab`. `WidgetCanvasActivity` acts strictly as a lightweight configure trampoline into `MainActivity`.
   - **Unclipped 4-Edge + Corner Resize Overlay & Downward Collision Push (`CanvasResizeOverlay.kt`, `WidgetGridModels.kt`)**: Resize handles render as a `zIndex(4f)` sibling overlay inside the full grid `Box` with `44.dp` unclipped hit targets and `rememberUpdatedState` gesture safety, paired with 1-tap size presets and Width/Height `− / +` steppers in `StudioCardResizeControls.kt`. Selected cards drag directly while unselected cards require long-press so vertical canvas scrolling works cleanly; `verticalScroll` locks while any move or resize is active and always unlocks on cancel/dispose. `GridLayoutReducer.resizeTile` accepts explicit named `(newColSpan, newRowSpan, newCol, newRow, isDesktop)` parameters and nudges bumped neighbors cleanly downward (`findFreePlacementAtOrBelow`) rather than teleporting them to row 0.
   - **BANNED ANTI-PATTERN — Positional `resizeTile(...)` Calls & Clipped Child Resize Handles** offset outside a tile's own `Box`.

5. **Versioning & Repo Hygiene (`app/build.gradle.kts`)**
   - **Mandatory Version Increment Rule**: Every user-installable revision increments `versionCode` (currently `9`) and `versionName` (`"2.4.1"`) in `app/build.gradle.kts`.
   - Build outputs (`*.apk`) and `*_modifications_rev_*.md` are gitignored; `gradle/gradle-daemon-jvm.properties` pins `toolchainVersion=21`; `warningsAsErrors = true` is enforced on `lintDebug`.
