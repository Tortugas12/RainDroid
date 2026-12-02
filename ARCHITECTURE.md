# RainDroid Architecture & Engineering Invariants (`v2.0.0`)

> Living architectural specification for **RainDroid** (`com.raindroid.app`), an Android 17 (`compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`) Rainmeter-inspired widget-first HUD canvas, rock-solid live Media Engine, Smart Decks auto-switcher, `AppWidgetHost` Smart Folder deck, Webhook automation dashboard, and Spotlight device assistant.

---

## 1. Core Architectural Pillars

1. **WCAG AA Theme & Rainmeter Skin Engine (`core/design/`)**
   - Five surface styles via `SurfaceStyle` (all UI labels read `.displayName`): `FRAMELESS`, `FROSTED_GLASS`, `SOLID_CARD`, `GRADIENT`, `IMAGE_BACKDROP`.
   - Nine `ThemePresetId` modes: `FOLLOW_SYSTEM`, `OBSIDIAN_HUD`, `FROSTED_GLASS`, `EDITORIAL_MINIMAL`, `CYBER_TELEMETRY`, `STUDIO_PAPER`, `ALBUM_ADAPTIVE`, `WALLPAPER_CHAMELEON` (`WallpaperChameleonExtractor` using `WallpaperManager.getWallpaperColors(FLAG_SYSTEM)`), and `CUSTOM` (`CustomThemeEditorDialog`).
   - **WCAG Contrast Contract (`ColorMath.auditThemePalette`)**:
     - Computes complete Material 3 `ColorScheme` roles including `surfaceContainerLowest`, `surfaceContainerLow`, `surfaceContainer`, `surfaceContainerHigh`, `surfaceContainerHighest`, `primaryContainer`, `onPrimaryContainer`, `secondaryContainer`, and `onSecondaryContainer`.
     - Enforces `>= 4.5:1` contrast for all primary ink pairs (`onBackground`, `onSurface`, `onPrimary`, `onSecondary`, `onPrimaryContainer`, `onSecondaryContainer`) and `>= 3.5:1` (`>= 3.0:1` minimum) for muted ink (`onSurfaceVariant`).
     - Every translucent `Surface(color = ...copy(alpha = ...))` explicitly passes `contentColor = MaterialTheme.colorScheme.onSurface` so Material 3's `contentColorFor()` never falls back to `Color.Unspecified`.
   - **Clean Card Defaults**: `CardStyleOverride.showHeader` defaults to `false` across all cards and built-in skin packs.

2. **True Proportional 2D Grid Engine & Stacked Multi-Page Slots (`widget/`)**
   - `GridGeometryCalculator` drives both Compose (`InteractiveGridCanvas`, `CanvasMiniaturePreview`) and Jetpack Glance (`RainDroidGlanceWidget`), ensuring pixel-identical sibling heights and zero dead space when widgets stretch vertically.
   - `InteractiveGridCanvas` offsets edge/corner resize pills outward (`-6.dp` / `+6.dp` with `zIndex(3f)` and `28dp` invisible touch slop) so handles never clip card text.
   - **Stacked Multi-Page Slots**: `GridTileSpec` supports `stackedModules: List<WidgetModuleType> = emptyList()` (up to 3 cards) and `activeStackIndex: Int = 0` with full backward-compatible JSON decoding for `rev_01` layouts. Glance renders a minimal corner dot-indicator pill wired to `CycleStackedTileActionCallback`.

3. **16-Card Modular Catalog (`WidgetModuleType`)**
   - *Time & Weather*: `CLOCK`, `ANALOG_CLOCK`, `WEATHER`
   - *Productivity & Planning*: `CALENDAR`, `NOTES`, `COUNTDOWN`, `FOCUS_TIMER`
   - *Media & Alerts*: `MEDIA`, `NOTIFICATIONS`
   - *Apps & Navigation*: `SMART_FOLDER`, `QUICK_DOCK`
   - *Assistant & Automation*: `COMMAND_PILL`, `WEBHOOK`
   - *System & HUD*: `TELEMETRY`, `BATTERY_DETAIL`, `CUSTOM_BANNER`
   - Typed per-tile JSON payloads (`CountdownTileConfig`, `CustomBannerTileConfig`, `QuickDockTileConfig`, `MediaTileConfig`, `WebhookTileConfig`) encoded/decoded via `TileConfigCodec`.

4. **Custom Vector Icon Registry (`RainDroidIcons` + `res/drawable/ic_rd_*.xml`)**
   - 61 bespoke `24dp × 24dp`, `1.75dp` stroke Android Vector Drawables (including `ic_rd_webhook.xml`). Zero raw Unicode emojis anywhere in Kotlin UI or Glance code.

---

## 2. Database Schema (Room 3, `version = 3`)

Room 3 (`RainDroidDatabase`, `version = 3`, `exportSchema = true`) with non-destructive `suspend` migrations `MIGRATION_1_2` and `MIGRATION_2_3`:
- `widget_configs` (`WidgetConfigEntity`): Placed home-screen widget instances.
- `saved_widget_designs` (`SavedWidgetDesignEntity`, v2): Reusable user custom widget library.
- `smart_deck_profiles` (`SmartDeckProfileEntity`, v3): Context-aware Smart Deck profiles (`Default`, `Work / Desk`, `Commute / Audio`, `Night / Wind-Down`) with `triggerType`, time windows, Bluetooth device filter, and priority.
- `style_presets` (`StylePresetEntity`): Saved/imported RainSkin presets.
- `smart_folders` (`SmartFolderEntity`) & `deck_folder_items` (`DeckFolderItemEntity`): Polymorphic items (`APP`, `SHORTCUT`, `INTERNAL_WIDGET`, `EXTERNAL_APPWIDGET_HOOK`).
- `pinned_notes` (`PinnedNoteEntity`): Interactive notes & on-widget checklists.

---

## 3. Rock-Solid Media Engine Architecture (`media/`)

### 3.1 Process-Lifetime Observer & Automatic Listener Rebind
- `RainDroidApplication.onCreate()` starts `container.systemVolumeObserver.start()` once for the process lifetime (`MediaHubPopupActivity` never stops it; it only calls `refreshVolume()` on open) and invokes `RainNotificationListenerService.requestRebindIfPermitted(this)`.
- `RainNotificationListenerService.forceRebind(context)` calls `NotificationListenerService.requestRebind()`, and if the listener remains disconnected after `1.5 s`, toggles `PackageManager.setComponentEnabledSetting(DISABLED -> ENABLED, DONT_KILL_APP)` to force Android's `NotificationManagerService` to rebind.
- `RainNotificationListenerService.schedulePostCommandSync(300L)` schedules both a `300 ms` primary check and a `900 ms` follow-up check that refresh `MediaSessionManager.getActiveSessions()`, refresh notification tokens, run `AudioManager.isMusicActive` truth reconciliation, and call `WidgetSyncCoordinator.requestImmediateMediaRefresh()`.

### 3.2 Non-Destructive `ActiveMediaSessionRegistry`
- Maintains separate `ConcurrentHashMap` stores (`sessionManagerControllers` and `notificationTokenControllers`) so notification-derived tokens are never wiped when `MediaSessionManager` fires.
- Registers both `MediaController.Callback` (`onPlaybackStateChanged`, `onMetadataChanged`, `onExtrasChanged`, `onSessionDestroyed`) and `MediaControllerCompat.Callback` (`onShuffleModeChanged`, `onMetadataChanged`, `onPlaybackStateChanged`) **only** when a `sessionToken` is newly observed, and unregisters only when removed from both sources or destroyed.
- **Active-Playing Promotion & 15 s Switch Grace Period (`selectPrimaryPackage`)**:
  1. Immediately promotes any non-grace-blocked `STATE_PLAYING` or `STATE_BUFFERING` controller (updating `preferredSourcePackage` and pausing the previous source).
  2. Otherwise honors `preferredSourcePackage` if present.
  3. Otherwise selects the most recently updated active controller.
- Extrapolates live position via `basePosition + ((elapsedRealtime - lastPositionUpdateTime) * playbackSpeed)` clamped to `[0, durationMs]`.

### 3.3 6-Stage Cold-Start Wake & First-Click Command Pipeline (`AndroidMediaSystemBridge`)
1. **Active Controller Dispatch**: Bitmask-aware `PLAY_PAUSE`/`PLAY`/`PAUSE`/`NEXT`/`PREVIOUS` with `dispatchControllerMediaKey` fallback; `SKIP_FORWARD`/`SKIP_BACKWARD` supporting `adapter.preferNativeSkipAction`, custom `PlaybackState.CustomAction`, `fastForward()`/`rewind()`, live-position `seekTo(pos ± stepMs)`, and media key fallback; `TOGGLE_SHUFFLE`/`TOGGLE_LIKE` with custom action → notification `PendingIntent` → `MediaControllerCompat` (`withCompatReady` 150 ms guard).
2. **Stage 1 — `MediaBrowser` Session Token Direct Dispatch**: Queries `android.media.browse.MediaBrowserService`, connects, creates & registers `MediaController(appCtx, browser.sessionToken)` inside `onConnected()`, dispatches the command immediately, and keeps the browser connected for `2500 ms` before disconnecting.
3. **Stage 2 — `MediaSessionService` Bind Wake**: Queries `androidx.media3.session.MediaSessionService` and `android.media.MediaSession2Service`, binds with `BIND_AUTO_CREATE`, waits briefly for session registration, dispatches the command, and unbinds after `2500 ms`.
4. **Stage 3 — Targeted `ACTION_MEDIA_BUTTON` Broadcast**: Queries declared broadcast receivers for `pkg` and sends `ACTION_DOWN` + `ACTION_UP` `KeyEvent` directly to each receiver `ComponentName`.
5. **Stage 4 — Global `AudioManager.dispatchMediaKeyEvent`**: Used only when no specific package is targeted or Stages 1–3 found no service/receiver.
6. **Stage 5 — Silent Verification & Un-Debounced Glance Redraw**: Triggers `300 ms` + `900 ms` post-command sync and `WidgetSyncCoordinator.requestImmediateMediaRefresh()` bypassing debounce for all widgets containing a `MEDIA` tile.

### 3.4 Manual Media Source Manager (`InstalledMediaAppScanner`)
- Enforces a strict non-media/system denylist (`com.android.bluetooth`, `com.google.android.googlequicksearchbox`, `com.google.android.apps.translate`, `com.cxinventor.file.explorer`, TikTok, system packages) unless on the curated 25-app media allowlist or explicitly pinned by the user (`pinnedMediaPackages`), while honoring `hiddenMediaPackages` and user ordering.

---

## 4. Exact Pinning, Smart Decks, `AppWidgetHost` & Webhooks

### 4.1 Exact `designId` Widget Pinning & Native Previews
- `requestPinRainDroidWidget(context, archetype, designId)` persists `pendingPinDesignId` + `pendingPinTimestampMs` to DataStore and passes an explicit `PendingIntent` (`FLAG_UPDATE_CURRENT | FLAG_MUTABLE`) targeting exported=`false` `PinWidgetConfirmedReceiver`.
- `PinWidgetConfirmedReceiver` resolves the `SavedWidgetDesignEntity` or `BuiltInWidgetTemplates` entry, instantiates it into Room for the new `appWidgetId`, clears `pendingPinDesignId`, and refreshes immediately.
- Launchers that omit `successCallback` are handled seamlessly by a 30-second `pendingPinDesignId` fallback inside `BaseRainDroidWidgetReceiver.onUpdate` and `RainDroidGlanceWidget.provideGlance`.
- All four `res/xml/widget_info_*.xml` files wire static dark-glass `android:previewLayout` XML previews (`widget_preview_*.xml`).

### 4.2 Smart Decks Engine (`core/decks/SmartDeckEngine.kt`)
- Evaluates profiles by descending `priority` against three live context triggers:
  - **Bluetooth Audio**: `AudioManager.registerAudioDeviceCallback` (A2DP / BLE headset / BLE speaker / SCO) with optional device-name substring filter.
  - **Desktop / External Display Mode**: `DisplayManager` external displays, `UI_MODE_TYPE_DESK`, or `smallestScreenWidthDp >= 840`.
  - **Time Window**: Minute-of-day matching including overnight windows (e.g., `22:00 → 06:30`), checked in `WidgetPeriodicSyncWorker` and on app/config changes.

### 4.3 3rd-Party `AppWidgetHost` Lifecycle (`ThirdPartyWidgetHostManager`)
- Uses dedicated `AppWidgetHost(applicationContext, 0x5241494E)`.
- `DeckPopupActivity.onStart()` invokes `startListening()` and `onStop()` invokes `stopListening()`.
- `FoldersVaultScreen` orchestrates `allocateAppWidgetId()` → `ACTION_APPWIDGET_PICK` → `ACTION_APPWIDGET_BIND` (if needed) → provider `ACTION_APPWIDGET_CONFIGURE` (if declared) → persists `ExternalAppWidgetPayload` (`DeckItemType.EXTERNAL_APPWIDGET_HOOK`).
- `ExternalAppWidgetHostPanel` renders live `AppWidgetHostView` via `AndroidView` with `updateAppWidgetSize(...)` and provides a clean Remove / Rebind fallback if the provider app is uninstalled.

### 4.4 Webhook Execution Model (`WebhookHttpExecutor` + `TriggerWebhookActionCallback`)
- Executes `GET` or `POST` requests via `HttpURLConnection` on `Dispatchers.IO` with a `6,000 ms` connect/read timeout and optional locally-stored auth header (masked via `PasswordVisualTransformation` in UI).
- Persists `lastStatusCode`, `lastStatusLabel`, and `lastCheckedEpochMs` into the tile's `customConfigJson`, shows Toast feedback, and refreshes the Glance widget immediately.
- `WidgetPeriodicSyncWorker` periodically GET-pings any configured `pingUrl` to keep server health indicators fresh.

---

## 5. Verification Gates & Banned Anti-Patterns

| Gate / Anti-Pattern | Verification Rule |
| :--- | :--- |
| Zero `TODO`/`FIXME`/stubs | `grep -rn "TODO\|FIXME\|placeholder" app/src/main/java/` → 0 matches |
| Explicit `contentColor` on translucent Surfaces | Every `surface.copy(alpha = ...)` in `ui/popup/` & `ui/command/` & `ui/canvas/` passes `contentColor = MaterialTheme.colorScheme.onSurface` |
| WCAG AA contrast across all presets | `ThemeContrastAuditTest` (`>= 4.5:1` primary, `>= 3.0:1` muted across all `ThemePresetId` & skin packs) |
| Zero raw Unicode emojis | 0 matches across `app/src/main/java/` |
| Zero `configuration_optional` in widget XML | 0 matches in `res/xml/` |
| Strict Gradle build & Lint | `./gradlew testDebugUnitTest lintDebug assembleDebug` → 0 errors, 0 warnings (`warningsAsErrors = true`) |
