# RainDroid Architecture & Engineering Invariants

> Living architectural specification for **RainDroid** (`com.raindroid.app`), an Android 17 (`compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`) Rainmeter-inspired widget-first HUD canvas, floating Smart Folder deck, and device assistant.

---

## 1. Core Architectural Pillars

1. **Rainmeter-Inspired Skin Engine (`core/design/`)**
   - Supports five surface styles via `SurfaceStyle`:
     - `FRAMELESS`: `0%` fill and `0dp` border with crisp contrast shadows so clocks, gauges, weather, media, and docks float seamlessly over the user's wallpaper.
     - `FROSTED_GLASS`: Translucent tinted fill (`40%–82%` alpha) with a `1dp` specular rim border.
     - `SOLID_CARD`: High-legibility opaque or near-opaque card surface.
     - `GRADIENT`: Two-stop linear gradient container/tile surface.
     - `IMAGE_BACKDROP`: User-cropped image backdrop with adjustable scrim opacity.
   - Composable visual meters via `MeterStyle`: `LINEAR_BAR`, `CIRCULAR_GAUGE` (pre-rendered downsampled Glance-safe `Bitmap`), `SEGMENTED_PILL`, and `TEXT_ONLY`.
   - Every tile on a widget canvas can independently override visual tokens through `CardStyleOverride`.
   - Ships with 5 curated Rainmeter-inspired starter Skin Packs (`BuiltInSkinPacks`) and full single-skin `.rainskin.json` export/import (`BackupSerializerV2`).

2. **Custom Vector Icon Registry (`RainDroidIcons` + `res/drawable/ic_rd_*.xml`)**
   - All icons across Compose and Jetpack Glance are rendered from `24dp × 24dp`, `1.75dp` stroke custom Android Vector Drawables mapped centrally in `RainDroidIcons.kt`.
   - **Strict Ban**: Raw Unicode emojis (`⚙`, `📁`, `📂`, `⏮`, `▶`, `⏸`, `⏭`, `☑`, `☐`, `☀`, `🌧`) are banned anywhere in Kotlin UI or Glance widget code.

3. **Shared UI Primitives (`core/ui/`)**
   - `RainCard`: Consistent container honoring `SurfaceStyle`, elevation, border rim, and hover state.
   - `RainSectionHeader`: Standard typography and optional action slot for every section.
   - `RainEmptyState`: Uniform icon + headline + guidance + primary CTA when lists/canvases are empty.
   - `RainStatusBanner`: Typed Info / Warning / Error inline banner for permissions, weather errors, and sync state.
   - `DesktopInputModifiers`: Shared pointer hover highlight and secondary-click (right-click) context triggers for ChromeOS / Googlebook OS / tablet pointer environments.

4. **Screen Parity Matrix**
   - **Top-Level Studio Roots** (`Widgets`, `Folders & Vault`, `Settings`): Never render a Back button on root destinations; restore scroll state (`rememberLazyGridState` / `rememberLazyListState`); use adaptive `NavigationBar` (<840dp) and `NavigationRail` (>=840dp).
   - **Settings Taxonomy**: Strictly five functionally isolated domains—(1) Appearance & Skin Studio, (2) Media & Audio (+ Active Session Inspector), (3) Clock, Weather & Calendar, (4) Notifications & Privacy, (5) Backup, Permissions & System. Never mix unrelated settings.
   - **Widget Canvas Editor (`WidgetCanvasActivity`)**: Live data-backed preview over a selectable simulated wallpaper backdrop; direct drag-and-drop cell swap/move and span resize; per-card `CardStyleOverride` inspector; `Esc` closes inspector then exits.
   - **Floating Smart Folder (`DeckPopupActivity`)**: Anchor-clamped via `calculateAnchoredPopupOffset`, `maxHeight = 72%` of container, internal `verticalScroll`, `Esc`/scrim dismiss.
   - **Command Palette (`CommandPaletteActivity`)**: Spotlight floating bar (`maxWidth = 560.dp`), auto-focused input, Up/Down + Enter navigation, inline math/unit evaluator and `note:` quick capture.
   - **Zero Leaked Internal Jargon**: Never display raw `#appWidgetId`, enum names, or raw package strings in primary user-facing titles.

---

## 2. Polymorphic Smart Folder Schema (Rev 02 `AppWidgetHost` Ready)

Room 3 (`RainDroidDatabase`, `version = 1`, `exportSchema = true`) stores Smart Folder entries in `DeckFolderItemEntity` with a polymorphic `DeckItemType`:
- `APP`: `AppPayload(packageName, activityName)`
- `SHORTCUT`: `ShortcutPayload(uriOrIntent, iconName, tintHex)`
- `INTERNAL_WIDGET`: `InternalWidgetPayload(moduleType, configJson)` (Media Player, Month Calendar, Notes/Checklists, Telemetry)
- `EXTERNAL_APPWIDGET_HOOK`: Reserved `ExternalAppWidgetPayload(hostWidgetId)` contract so Rev 02 `AppWidgetHost` 3rd-party widget hosting drops in without schema migration.

---

## 3. Critical Platform & Safety Invariants

### 3.1 Notification & Media Listener Reliability
- `RainNotificationListenerService` **MUST** declare `android:exported="true"` and `android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"` in `AndroidManifest.xml`.
- Register `MediaSessionManager.OnActiveSessionsChangedListener` and `MediaController.Callback` explicitly on `Handler(Looper.getMainLooper())`.
- Dual-path session discovery: always fall back to `StatusBarNotification` `EXTRA_MEDIA_SESSION` token + notification metadata/actions when `getActiveSessions()` lags.
- Serialized background wake pipeline: `MediaBrowser` -> `MediaSessionService` -> targeted `ACTION_MEDIA_BUTTON` -> foreground activity launch only when all background wake paths fail.
- Pause all other active sessions on source switch and enforce `SOURCE_SWITCH_GRACE_PERIOD_MS = 4000L` so stale callbacks cannot hijack UI state.

### 3.2 Android 17 (`targetSdk = 37`) & Jetpack Glance `1.2.0` Invariants
- **Zero-Arg `ActionCallback`s**: Every `ActionCallback` subclass MUST have a public no-arg constructor and receive parameters solely via `ActionParameters.Key`. Keep rules in `proguard-rules.pro` protect all `ActionCallback` subclasses.
- **Bitmap Memory Cap**: Downsample app icons to `<= 96px`, circular arc gauges to `<= 128px`, and album art to `<= 192px` (`RGB_565` for opaque backdrops). Hoist shared bitmap decodes **before** `provideContent` so `SizeMode.Exact` deduplicates bitmaps across orientations.
- **Composition Error Fallback**: `RainDroidGlanceWidget.onCompositionError` pushes a zero-bitmap text-only `RemoteViews` fallback so widgets never freeze on "Can't load widget".
- **Explicit App-Scoped Redraws**: Every `updateAppWidgetState` call MUST be followed by `RainDroidGlanceWidget().update(context, glanceId)` inside `WidgetSyncCoordinator` (application-scoped coroutine, debounced).
- **No Foreground Services from Broadcasts**: Never call `startForegroundService()` from `AppWidgetProvider` or `ActionCallback`; use `WorkManager` (`WidgetPeriodicSyncWorker`) for periodic sync.

### 3.3 Input, Memory & Network Discipline
- **Keyboard Safety**: Global `Ctrl+K` opens Command Palette and `Esc` dismisses dialogs/overlays. Never bind bare character keys (such as `Key.Slash`) globally where a text input may hold focus.
- **Single-Pass App Scan**: `AppLauncherRepository.loadInstalledApps()` caches installed packages in memory and passes that set directly to `cleanupUninstalledApps(installedPackages)`—never scanning `PackageManager` twice on resume, and never truncating app lists with `.take(40)`.
- **Typed Weather Errors**: `WeatherRepository` returns `WeatherResult.Success` or `WeatherResult.Error(reason, cachedFallback)` with unwrapped `cause` diagnostics and never hides errors via `.getOrNull()`.
- **Adaptive Widget Columns**: Folder and tile grids compute column count dynamically from `LocalSize.current.width`—never hardcoding `chunked(4)`.

---

## 4. Banned Anti-Patterns (Enforced by CI & Phase Audits)

| Anti-Pattern | Enforcement Rule |
| :--- | :--- |
| Raw Unicode emojis in Kotlin code | `grep -rn '[⚙📁📂⏮▶⏸⏭☑☐☀🌧]' app/src/main/java/` -> 0 matches |
| Non-exported `NotificationListenerService` | `android:exported="true"` required in `AndroidManifest.xml` |
| `startForegroundService` inside `widget/` | `grep -rn 'startForegroundService' app/src/main/java/com/raindroid/app/widget/` -> 0 matches |
| Silent weather failures via `getOrNull()` | `grep -rn 'getOrNull()' .../WeatherRepository.kt` -> 0 matches |
| Hardcoded `chunked(4)` in widget grids | `grep -rn 'chunked(4)' app/src/main/java/com/raindroid/app/widget/` -> 0 matches |
| Bare `Key.Slash` global interception | 0 matches in `MainActivity.kt` |
| Truncated `.take(40)` app lists | 0 matches in `ui/` |
| Raw `#appWidgetId` leaks in UI titles | 0 matches in `WidgetsHubScreen.kt` & `WidgetCanvasActivity.kt` |
| `ActionCallback` with constructor args | All `ActionCallback` implementations have public zero-arg constructors |
