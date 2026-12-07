# RainDroid (`v2.2.0`)

**Rainmeter-inspired Glance-to-Popup HUD canvas for Android — clean, scannable home-screen widgets paired with a standout Quick Dock launcher, unified-order floating Smart Folders, configurable stacked card pagers, Smart Decks auto-switching, and a Custom Theme Color Studio.**

---

## What's Inside

- **Standout Quick Dock Card (`SMART_FOLDER`)**:
  - **Launcher Strip Mode (Default)**: Shows your pinned apps and web shortcuts directly on the home-screen card for 1-tap launching (keeping internal and 3rd-party widgets tucked cleanly inside the floating popup), with a dedicated right-edge **Dock** button to open the full popup.
  - **Open Dock Button Mode**: Switch any Quick Dock card to a sleek compact **"Open Dock"** tile in Style Studio whenever you want a minimal folder trigger even with pinned apps inside.
  - **Unified Popup Ordering**: Arrange apps, shortcuts, internal RainDroid widgets, and 3rd-party `AppWidgetHost` widgets in any vertical order in **Folders & Vault** — the floating popup honors your exact `sortOrder`.
- **Glance-to-Popup HUD Model**:
  - **Clock / Analog Clock** → Native live `TextClock` on the widget; tap for Stopwatch, Focus/Quick Timer presets, and 1-tap **Open Clock**.
  - **Weather** → Optional per-card **Show 3-Day Forecast** toggle (clean current-conditions-only or compact 3-day strip); tap for the full 5-day Open-Meteo popup.
  - **Calendar & Pinned Notes** → Clean top-aligned lists with interactive on-widget checklists; tap for monthly calendar or full note editor.
  - **Media** → Pure HUD card with album art and source badge; tap anywhere for the floating **Media Hub** with 60 fps audio visualizer, transport controls, volume, sleep timer, and source switcher.
  - **Telemetry / Battery** → Live Battery %, charging status, RAM, Storage, Network, and 1-tap **Battery Settings**.
  - **Notifications** → Filtered notification stream; tap any row in the popup to jump straight to that app.
- **Configurable Stacked Card Slots**:
  - Stack up to 3 cards in a single grid slot and switch cleanly with dedicated **Prev (`<`) / Next (`>`)** arrow buttons and active-page dots.
  - Pick **Corner Arrows** (side-by-side arrows with dots underneath in the bottom-right corner) or **Bottom Single-Line** (`< • • >` along the bottom edge) per card in Style Studio.
- **2D Direct-Manipulation Visual Canvas (`WidgetCanvasActivity`)**:
  - WYSIWYG card previews, drag-and-drop grid editing, per-card surface/font/meter styling, **Save & Pin** for unpinned designs, rotation state preservation, and an unsaved-changes guard on Back.

---

## Handy Tips & Controls

- **Long-press / Drag in Canvas**: Drag any card to move it, or grab the outer edge/corner handles to resize across columns and rows.
- **Customize Quick Dock**: Tap a Quick Dock card → **Data** tab to pick its linked folder, switch between **Launcher Strip** and **Open Dock Button**, and set max direct-launch slots (`2`–`5`).
- **Reorder Popup Items**: In **Vault → Smart Folders**, use the `↑` / `↓` arrows to place widgets above or below your shortcuts and apps — the floating dock reflects that exact order.
- **Tune Weather Density**: Tap a Weather card → **Data** tab → toggle **Show 3-Day Forecast** off on compact `2×1` slots for a cleaner temperature-only HUD.
- **Switch Stacked Cards**: Tap the dedicated `<` or `>` arrows on any stacked card to flip backward or forward, and choose **Corner Arrows** vs. **Bottom Single-Line** per card in **Data**.

---

## Build & Verification

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for system invariants, database schema, and module boundaries.
