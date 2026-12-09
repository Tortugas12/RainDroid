# RainDroid (`v2.5.0`)

**A fast, responsive home-screen Dashboard widget for Android — one unified Live-Preview Studio, 1:1 Glance-accurate editable themes, fluid dynamic scaling across all 16 cards, a standout Floating Glass Launch Shelf Quick Dock, and instant card-matched 120fps popups.**

---

## What's Inside

- **One Canonical Dashboard Widget (`FullDeckReceiver`)**:
  - One resizable **RainDroid Dashboard** widget in Android's picker backed by a single canonical config. Removing and re-adding the widget never loses your layout, and opening the app drops you straight into your **Live-Preview Dashboard Studio** with **250ms live auto-save** straight to your home screen.
- **Truly Responsive Resizing & Live Updates (`RainDroidGlanceWidget`, `WidgetReceivers`, `WidgetSyncCoordinator`)**:
  - Resizing the widget on your home screen (including Samsung One UI and Pixel Launcher) immediately recalculates live portrait/landscape bounds and scales every card's typography, icons, gauges, buttons, and list counts dynamically—zero frozen layouts or bottom dead space.
  - Media playback controls (`Play/Pause`, `Previous`, `Next`) and external player track changes immediately sync to all placed home-screen widgets.
- **Standout Quick Dock — Floating Glass Launch Shelf (`FolderGlanceTile`, `DeckPopupActivity`)**:
  - Large adaptive app icons (`48–68dp` scaled to card size, crisp `96px` bitmaps) evenly span the full card width inside a raised inner glass tray with zero wasted trailing space, paired with a dedicated accent-tinted **Dock · +N** pill on the right.
  - Opening the Quick Dock popup displays each pinned app's real launcher icon alongside your nested hidden widgets.
- **Full-Bleed Search & Full-Card Tap Media (`CommandPillTile`, `MediaGlanceTile`)**:
  - **Search:** Stretches edge-to-edge across its card with dynamic height/icon/font scaling and a subtle right-side `⌘` quick badge when wide (or direct dock apps when configured).
  - **Media:** Artwork-forward 2×2 and wide layouts with scaled transport controls; tapping anywhere on the Media card outside the transport buttons opens **Media Hub** immediately.
- **Unified Dynamic Scaling Across All 16 Cards (`TileSizeClass`, `widget/modules/`)**:
  - Every built-in card—Clock, Analog Clock, Weather (3–5 day adaptive forecast), Calendar, Media, Bento Status Bar, Quick Dock, Search, Notes, Notifications, Focus Timer, Countdown, Telemetry, Battery Detail, Custom Banner, and Webhook—scales smoothly with its live card width and height and uses direct `PendingIntent` launches.
- **Live-Preview Studio & Card-Matched Popups (`StudioWorkbench`, `RainPopupShell`)**:
  - Pinned live dashboard preview with a 3-tab workbench (**Layout**, **Theme**, **Card**), 1:1 Glance-native styling (`Frameless`, `Frosted Glass`, `Solid Card`; `Sans`, `Mono`, `Serif`), editable pre-made themes with 1-tap **Reset to Default**, and zero-flash 120ms card-matched popups.

---

## Handy Tips & Controls

- **Resize Directly on Your Home Screen:** Drag the widget handles on your home screen at any time—every card automatically reflows and scales its fonts, icons, gauges, forecast days, and list rows to fit cleanly.
- **Two Ways to Resize Cards in Studio:** Tap a card on the live preview to select it—then either tap a quick size preset / `− +` stepper in the **Card** tab, or drag any of its 4 edge handles or corner handle. Bumped neighbors shift cleanly downward.
- **Tap Anywhere on Media for Full Controls:** Tap Prev, Play/Pause, or Next directly on the widget, or tap anywhere else on the Media card (artwork, title, background, or progress bar) to pop open the full **Media Hub**.
- **Quick Dock Setup Without Leaving Studio:** Tap a Quick Dock card on the live preview, tap **+ New Folder** (or pick an existing folder), and add, remove, or reorder apps right in the **Card** tab.
- **Editable Pre-Made Themes:** Pick a built-in theme in the **Theme** tab, tweak colors or opacity freely, and tap **Reset to Default** anytime to restore the original factory pack.

---

## Build & Verification

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for engineering invariants, database schema, and module boundaries.
