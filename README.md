# RainDroid (`v2.0.0`)

**Rainmeter-inspired widget-first HUD canvas, rock-solid live Media Engine & Audio Visualizer, Smart Decks auto-switching, 3rd-party `AppWidgetHost` Smart Folders, Server/Smart-Home Webhook tiles, Stacked Multi-Page Slots, and Custom Theme Color Studio for Android (phones, tablets, foldables, and Desktop / Googlebook OS).**

---

## Feature Showcase

- **Rainmeter-Inspired 2D Direct-Manipulation Canvas (`WidgetCanvasActivity`)**:
  - True proportional 2D grid engine (`GridGeometryCalculator`) shared between Jetpack Compose and Jetpack Glance — pixel-identical sibling card heights, zero bottom dead space when stretched, and outer-border non-clipping resize handles (`-6.dp` outward offset, `zIndex(3f)`).
  - Clean card headers off by default (`CardStyleOverride.showHeader = false`), toggleable per card in Style Studio.
  - 16 built-in modular cards across 6 categories: Digital Clock, Analog Clock, Weather (Open-Meteo 3-day), Calendar, Pinned Notes/Checklists, Countdown, Focus Timer, Media Player, Notifications, Smart Folder, Quick Dock, Command Bar, **Webhook / Server**, System Telemetry, Battery Ring, and Custom Banner.
- **Rock-Solid 6-Stage Media Engine & Floating Media Hub (`MediaHubPopupActivity`)**:
  - Non-destructive `ActiveMediaSessionRegistry` merging `MediaSessionManager` and notification `MediaSession.Token` controllers without wiping active callbacks, with `MediaControllerCompat` shuffle/like callbacks and immediate **Active-Playing Promotion** (respecting a 15-second manual switch grace window).
  - Complete **6-Stage Cold-Start Wake & First-Click Command Pipeline** (`MediaBrowser` keep-alive direct token dispatch → `MediaSessionService`/`MediaSession2Service` bind wake → targeted `ACTION_MEDIA_BUTTON` broadcast → global media key fallback → 300 ms + 900 ms post-command session sync with `AudioManager.isMusicActive` truth reconciliation).
  - Un-debounced targeted Glance updates (`WidgetSyncCoordinator.requestImmediateMediaRefresh`) for instant Play/Pause & track sync.
  - **Manual Media Source Manager**: Strict junk/system package filtering (blocks Bluetooth, Google Search, Interpreter, File Explorers, TikTok, etc.) + curated 25-app media allowlist + full manual Add / Remove / Reorder controls.
  - **1-Tap Listener Health & Rebind**: Live status indicator (`Listener Connected`, `Rebinding...`, or `Grant Access`) and 1-tap **Reconnect Listener** recovery.
  - **Live 60 fps Audio Visualizer**: 16-bar harmonic spectrum canvas tinted with the active theme/album accent gradient that settles smoothly to a calm rest line when paused.
- **Exact Design Widget Pinning & Native Pin Previews**:
  - Pinning any saved custom design or pre-made template passes `designId` through `AppWidgetManager.requestPinAppWidget` (`PinWidgetConfirmedReceiver` + 30-second launcher fallback) and displays clean dark-glass XML `previewLayout` previews on Android 12+.
- **Smart Decks — Context-Aware Auto-Switching Profiles**:
  - Switch between `Default`, `Work / Desk`, `Commute / Audio`, and `Night / Wind-Down` manually from the Widgets Hub or Command Palette (`Ctrl+K`), or enable **Auto-Switch** driven by **Time Windows**, **Bluetooth Audio** (`AudioManager.registerAudioDeviceCallback`), and **Desktop / External Display Mode**.
- **3rd-Party Android Widget Hosting (`AppWidgetHost`) Inside Smart Folders**:
  - Embed live 3rd-party Android widgets directly inside translucent Smart Folder decks (`DeckPopupActivity`) via `+ Embed 3rd-Party Widget` alongside apps, web/deep-link shortcuts, and built-in Compose panels.
- **Interactive Server & Smart-Home Webhook Tiles (`WidgetModuleType.WEBHOOK`)**:
  - Trigger Home Assistant automations, Unraid/Docker endpoints, or custom REST `GET`/`POST` webhooks straight from your home screen with optional locally-stored auth headers, optional periodic health-check ping URLs, and live `200 OK · Just now` / `Offline` status badges.
- **Stacked Multi-Page Widget Slots**:
  - Stack up to 3 cards into a single grid slot and tap the minimal corner dot-indicator pill on your home screen to cycle modules without consuming extra home-screen space.
- **Full Custom Theme Color Studio & Wallpaper Chameleon Mode**:
  - Complete WCAG AA-audited Material 3 color system across every preset (`Follow System`, `Obsidian HUD`, `Frosted Glass`, `Editorial Minimal`, `Cyber Telemetry`, `Studio Paper`, `Album Adaptive`, **`Wallpaper Chameleon`**, and **`Custom`**).
  - Live visual **Custom Theme Color Studio** with 7 editable color roles, Hue/Saturation/Lightness sliders, curated swatches, `#RRGGBB` hex editing, real-time widget + popup preview, live WCAG contrast ratio badge, and 1-tap **Auto-Fix Text Contrast**.
- **Desktop & Googlebook OS Ready**:
  - Adaptive `NavigationBar` (phones) / `NavigationRail` (tablets & desktops `>= 840dp`), multi-window support, pointer hover/right-click context menus, `Ctrl+K` Spotlight Command Palette, and `Esc` overlay dismissal.

---

## Installation & Permissions Guide

### 1. Install `RainDroid-debug.apk`
1. Download [`RainDroid-debug.apk`](RainDroid-debug.apk) from the repository root (or build from source below).
2. On your Android device, enable **Install unknown apps** for your file manager or browser and install the APK.

### 2. Required & Optional Permissions
Open **RainDroid → Settings → Backup, Permissions & System → Permissions Checklist** to verify status:
- **Notification Access (Required for Media Sync & Notification Card)**:
  1. Tap **Grant Access** in the Media Hub header or Settings → Media & Audio.
  2. Enable **RainDroid Media & Notification Sync** in Android's Notification Access screen.
  3. If your device ever suspends background listeners after an OS update, tap **Reconnect Listener** in the Media Hub or Settings → Media & Audio to trigger `forceRebind()`.
- **Calendar (`READ_CALENDAR`, Optional)**: Enables upcoming agenda events on the Calendar card and Month Calendar folder panel.
- **Approximate Location (`ACCESS_COARSE_LOCATION`, Optional)**: Enables automatic city weather via Open-Meteo (or search any city manually in Settings → Clock, Weather & Calendar without location permission).
- **Battery Optimization Tip (Recommended for Reliable Media Sync & Smart Decks)**:
  - Set RainDroid's battery usage to **Unrestricted** (Android Settings → Apps → RainDroid → App battery usage → Unrestricted) so Android does not kill `RainNotificationListenerService` or `WorkManager` periodic sync in the background.

---

## How to Use RainDroid

### Designing & Pinning Custom Widgets
1. Open the **Widgets** tab to browse **My Custom Widgets**, **Active on Home Screen**, and **Pre-Made Templates**.
2. Tap **Customize** on any template or **New Widget → Design Custom Widget** to open the 2D Canvas Editor.
3. Drag cards to move them, drag the outer edge/corner pills to resize them, or tap empty `+` cells to open the 16-card **Card Gallery**.
4. Tap **Save to Library** to reuse the design anytime, then tap **Pin** on the card in **Widgets** — RainDroid pins that exact design straight to your home screen.

### Managing Media Sources & Troubleshooting Media Sync
1. Tap the **Source Pill** (e.g., `Spotify`) on any Media widget tile to open the floating **Media Hub**.
2. Tap **Edit Sources** (also available in **Settings → Media & Audio**) to remove unwanted apps (`×`), reorder sources (Up/Down), or tap **+ Add Source** to pin any launchable audio app.
3. If playback metadata pauses after prolonged sleep, verify the top status pill reads **Listener Connected** (green). If it shows **Listener Paused** or **Rebinding...**, tap **Reconnect Listener** once.

### Embedding 3rd-Party Widgets in Smart Folders
1. Open **Folders & Vault → Smart Folders**, tap **Add Items** on any folder, and choose **+ Embed 3rd-Party Widget**.
2. Pick any installed Android widget (e.g., smart-home controls, authenticator, transit tracker), approve binding if prompted, and complete the provider's setup screen.
3. Tap your Smart Folder on the home screen to open the floating deck with the live interactive 3rd-party widget embedded inside.

### Setting Up Home Assistant / Unraid Webhook Tiles
1. In the Canvas Editor, tap **Add Card → Assistant & Automation → Webhook / Server**.
2. Select the tile and tap **Data** to configure:
   - **Action Label** (e.g., `Toggle Office Lights` or `Restart Plex`)
   - **Webhook URL** & **HTTP Method** (`POST` or `GET`)
   - **Optional Auth Header & Token** (stored locally on device, masked in UI)
   - **Optional Health Ping URL** (polled periodically during background sync to display live server health)
3. Tap the tile on your home screen to execute the webhook immediately and update the live status badge.

### Stacking Multi-Page Slots & Configuring Smart Decks
- **Stacked Slots**: Select any tile in the Canvas Editor → **Data** → **Stacked Slot Pages (1/3)** and pick up to 2 additional modules. On your home screen, tap the subtle corner dot-indicator pill to cycle cards in place.
- **Smart Decks**: Toggle **Auto** on the **Smart Decks** card at the top of **Widgets** to switch themes automatically on Bluetooth Audio, External Display / Desktop Mode, or Night Time Window (`22:00–06:30`), or tap any profile chip (or run `deck <name>` in Command Palette `Ctrl+K`) for instant manual switching.

---

## Tech Stack
- **Android 17**: `compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 26`, AGP `9.3.3`, Kotlin `2.3.20`, KSP `2.3.6`
- **UI & Widgets**: Jetpack Compose BOM `2026.11.01`, Material 3 Adaptive `1.3.0`, Jetpack Glance `1.2.0`
- **Persistence & Sync**: Room 3 (`androidx.room3` `3.0.3`, schema v3 with `MIGRATION_1_2` & `MIGRATION_2_3`), DataStore Preferences `1.3.0`, WorkManager `2.12.0`, `androidx.media:media:1.7.0`
- **Custom Vector Iconography**: 61 bespoke `24dp` uniform-stroke `ic_rd_*.xml` vector drawables (zero raw Unicode emojis)

---

## Building & Testing
```bash
# Run all unit tests, strict Android Lint (warningsAsErrors), and build debug APK
./gradlew testDebugUnitTest lintDebug assembleDebug
```
The debug APK is produced at `app/build/outputs/apk/debug/RainDroid-debug.apk` and mirrored at [`RainDroid-debug.apk`](RainDroid-debug.apk) in the repository root.

See [ARCHITECTURE.md](ARCHITECTURE.md) for system design and engineering invariants, and [CHANGELOG.md](CHANGELOG.md) for full release history.

## License
MIT License — Copyright (c) 2026 Tortugas12. See [LICENSE](LICENSE).
