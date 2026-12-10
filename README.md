# RainDroid (`v2.7.1`)

**A fast, responsive home-screen Dashboard widget for Android — featuring One UI Glass hollow-stroke frosted cards, a 1:1 Live-Preview Studio, priority-sorted app-badge Notifications with a visual swipe-to-clear popup, an Android home-screen-style visual 3rd-party widget picker, full Quick Dock management right from Studio, and instant card-matched 120fps popups.**

---

## What's Inside

- **Priority-Sorted App-Badge Notifications (`NotificationsGlanceTile`, `NotificationsDetailPanel`, `RainNotificationListenerService`)**:
  - The Notifications card top-aligns its **"All caught up"** status and fills app icon badges strictly **left-to-right, top-to-bottom** in **Android notification shade priority order** (`NotificationListenerService.RankingMap`), using the exact same icon size as your Quick Dock for visual continuity.
  - Customize **Icon Columns** (`Auto`, `2`–`6`) per card in Studio, or tap the card to open the grouped popup where apps expand cleanly with full untruncated titles and crisp swipe-to-clear gestures.
- **Per-Card Headers & Visual-Only Custom Look (`StudioCardTab`, `StudioCardCustomLookSection`, `ThemeModels`)**:
  - Toggle any card's header individually (**Theme / Show / Hide**) and set a **Custom Header Label** directly in **Card Layout** without activating a custom card theme.
  - **Custom Look for This Card** stays strictly visual: Surface, Opacity, Corner Radius, 1dp Rim, Font, plus curated swatches, Theme reset, and custom `#RRGGBB` Hex inputs for **Surface Color** and **Outline Color**. Switching global themes or resetting Custom Look keeps your per-card header and layout choices intact.
- **Visual 3rd-Party Widget Picker & Full Studio Quick Dock Parity (`ThirdPartyWidgetPickerDialog`, `StudioCardTab`, `FoldersVaultScreen`)**:
  - Embed live 3rd-party Android widgets into any Quick Dock folder using a built-in **Visual Widget Picker** modeled on Android's home screen picker—grouped by app, searchable, and showing real widget previews and grid sizes with reliable Android 12–17 binding.
  - Manage every Quick Dock item type (**Apps**, **Link Shortcuts**, **Built-in Widgets**, and **3rd-Party Widgets**) directly from **Studio → Card** or **Folders & Vault**, and edit any folder shortcut's name, URL, icon, tint, or custom image right from the folder list.
- **One UI Glass & Crisp Hollow-Stroke Borders (`BuiltInSkinPacks`, `WidgetTileChrome`)**:
  - **One UI Glass** skin pack modeled on Samsung One UI Quick Settings—smoky dark-slate translucent glass, crisp white typography, 24dp pill corners, and a razor-sharp 1dp top-lit specular border with zero milky washout.
- **One Canonical Dashboard Widget & Unified Dynamic Scaling (`FullDeckReceiver`, `TileSizeClass`)**:
  - Single resizable **RainDroid Dashboard** widget backed by one canonical config with 250ms live auto-save, live One UI resize reconciliation, direct `PendingIntent` taps, and zero-flash card-matched popups across all 16 cards.

---

## Handy Tips & Controls

- **Match Your Dock & Notifications Grids:** Select either your **Quick Dock** or **Notifications** card in **Studio → Card** and pick `Auto` or `2`–`6` **Icon Columns**—both cards share the exact same icon tile geometry so icons line up cleanly across your dashboard.
- **Toggle Individual Card Headers Anytime:** In **Studio → Card → Card Layout**, switch **Card Header** between `Theme`, `Show`, and `Hide` per card without turning on Custom Look.
- **Give One Card Its Own Color Accent:** Turn on **Custom Look for This Card** in **Studio → Card** to pick a custom **Surface Color** or **Outline Color** from curated swatches or enter any `#RRGGBB` hex value—text contrast auto-adjusts for readability.
- **Build Your Quick Dock Without Leaving Studio:** Tap your Quick Dock card in Studio to add **Apps**, **Link Shortcuts**, **Built-in Widgets**, or **3rd-Party Widgets** (with live visual previews), reorder items, or tap the edit icon on any shortcut to update its name, link, or icon on the spot.
- **Triage Notifications Fast:** Glance at top-priority unread app badges on the Notifications card, tap to open the grouped popup, swipe left or right to dismiss an alert or app group from Android, or tap **Clear All** in the header.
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
