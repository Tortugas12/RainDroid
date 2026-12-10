# RainDroid (`v2.7.2`)

**A fast, responsive home-screen Dashboard widget for Android — featuring One UI Glass hollow-stroke frosted cards, a 1:1 Live-Preview Studio, priority-sorted app-badge Notifications with a visual swipe-to-clear & tap-to-open popup, an Android home-screen-style visual 3rd-party widget picker, full Quick Dock management with LAN + web favicon fetching, and instant card-matched 120fps popups.**

---

## What's Inside

- **Priority-Sorted App-Badge Notifications (`NotificationsGlanceTile`, `NotificationsDetailPanel`, `RainNotificationListenerService`)**:
  - The Notifications card top-aligns its **"All caught up"** status and fills app icon badges strictly **left-to-right, top-to-bottom** in **Android notification shade priority order** (`NotificationListenerService.RankingMap`), using the exact same icon size as your Quick Dock for visual continuity.
  - Tap the card to open the grouped popup where apps expand cleanly with full untruncated titles, tap any notification to jump directly into the alert (with Android 14–17 BAL opt-in and automatic shade clearing for `FLAG_AUTO_CANCEL` alerts), or swipe left/right to dismiss an alert or app group.
- **Per-Card Headers & Visual-Only Custom Look (`StudioCardTab`, `StudioCardCustomLookSection`, `ThemeModels`)**:
  - Toggle any card's header individually (**Theme / Show / Hide**) and set a **Custom Header Label** directly in **Card Layout** without activating a custom card theme.
  - **Custom Look for This Card** stays strictly visual: Surface, Opacity, Corner Radius, 1dp Rim, Font, plus curated swatches, Theme reset, and custom `#RRGGBB` Hex inputs for **Surface Color** and **Outline Color**. Switching global themes or resetting Custom Look keeps your per-card header and layout choices intact.
- **Quick Dock, Smart Favicon Fetching & Visual 3rd-Party Widget Picker (`ThirdPartyWidgetPickerDialog`, `ShortcutIconStore`, `StudioCardTab`, `FoldersVaultScreen`)**:
  - Embed live 3rd-party Android widgets and built-in RainDroid widgets into any Quick Dock folder alongside apps and web shortcuts—with decoupled section order and 2D grid arrangement so **Arrange Grid** never splits links above widgets.
  - 1-tap **Fetch Site Icon** supports both public websites (HTML `<link rel="icon">` discovery, redirects, `.ico` PNG extraction, and strict HTTPS) and self-hosted LAN services like NAS or Pi-Hole (`http://`, custom `:port`, `.local`, single-label hostnames, and LAN-only self-signed HTTPS).
  - Manage every Quick Dock item type (**Apps**, **Link Shortcuts**, **Built-in Widgets**, and **3rd-Party Widgets**) directly from **Studio → Card** or **Folders & Vault**.
- **One UI Glass & Crisp Hollow-Stroke Borders (`BuiltInSkinPacks`, `WidgetTileChrome`)**:
  - **One UI Glass** skin pack modeled on Samsung One UI Quick Settings—smoky dark-slate translucent glass, crisp white typography, 24dp pill corners, and a razor-sharp 1dp top-lit specular border with zero milky washout.
- **One Canonical Dashboard Widget & Unified Dynamic Scaling (`FullDeckReceiver`, `TileSizeClass`)**:
  - Single resizable **RainDroid Dashboard** widget backed by one canonical config with 250ms live auto-save, live One UI resize reconciliation, direct `PendingIntent` taps, and zero-flash card-matched popups across all 16 cards.

---

## Handy Tips & Controls

- **Match Your Dock & Notifications Grids:** Select either your **Quick Dock** or **Notifications** card in **Studio → Card** and pick `Auto` or `2`–`6` **Icon Columns**—both cards share the exact same icon tile geometry so icons line up cleanly across your dashboard.
- **Fetch Icons for Self-Hosted Links:** Add or edit any LAN link (like `http://192.168.1.x:8080`, `http://pihole.local/admin`, or `http://nas:8080`) and tap **Fetch Site Icon**—RainDroid automatically inspects the page's icon tags and caches a crisp 96×96 PNG.
- **Toggle Individual Card Headers Anytime:** In **Studio → Card → Card Layout**, switch **Card Header** between `Theme`, `Show`, and `Hide` per card without turning on Custom Look.
- **Give One Card Its Own Color Accent:** Turn on **Custom Look for This Card** in **Studio → Card** to pick a custom **Surface Color** or **Outline Color** from curated swatches or enter any `#RRGGBB` hex value—text contrast auto-adjusts for readability.
- **Triage Notifications Fast:** Glance at top-priority unread app badges on the Notifications card, tap to open the grouped popup, tap any alert to jump straight into it, swipe left or right to dismiss an alert or app group from Android, or tap **Clear All** in the header.
- **Tap Anywhere on Media for Full Controls:** Use Prev, Play/Pause, or Next right on the card, or tap anywhere else on the Media card to pop open the full **Media Hub**.

---

## Build & Verification

```bash
# Linux / macOS
./gradlew testDebugUnitTest lintDebug assembleDebug

# Windows PowerShell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for engineering invariants, database schema, and module boundaries.
