# RainDroid (`v2.1.0`)

**Rainmeter-inspired Glance-to-Popup HUD canvas for Android — clean, scannable home-screen widgets that open rich translucent popups with full controls on tap, paired with custom-arranged Smart Folders, Smart Decks auto-switching, and a Custom Theme Color Studio.**

---

## What's Inside

- **Glance-to-Popup HUD Model**:
  - **Home Screen Cards Stay Clean**: Each widget card shows just the essential glanceable info — no cramped 16px transport buttons or truncated forecasts.
  - **Tap Any Card for Its Live Popup**:
    - **Clock / Analog Clock** → Live clock, interactive **Stopwatch** (Start / Lap / Reset), **Focus / Quick Timer** presets, and 1-tap **Open Clock**.
    - **Calendar** → Interactive **Monthly Calendar** grid with event dots, per-day agenda inspection, and 1-tap **Open Calendar**.
    - **Weather** → Current conditions + **5-Day Forecast** (Open-Meteo) with manual **Refresh**.
    - **Media** → Pure HUD card (album art, track title, artist, source badge, playing state); tapping anywhere opens the translucent **Media Hub Popup** with 60 fps audio visualizer, transport controls, volume, sleep timer, and source switcher.
    - **Telemetry / Battery** → Live Battery %, charging status, RAM, Storage, Network, and 1-tap **Battery Settings**.
    - **Notes** → Interactive checklist toggles right on the widget, plus full checklist editor & quick-add inside the popup.
    - **Notifications** → Active filtered notifications inside the popup; tap any row to jump straight to that app.
- **Native Live `TextClock`**: Digital Clock tiles tick every minute natively via `TextClock` without draining battery.
- **Custom-Arranged Smart Folders**: Place apps and shortcuts in any grid slot you want — leave empty spaces for visual grouping, swap slots freely, or embed hidden RainDroid / 3rd-party `AppWidgetHost` widgets.
- **2D Direct-Manipulation Visual Canvas (`WidgetCanvasActivity`)**:
  - WYSIWYG card previews matching pinned home-screen widgets, drag-and-drop grid editing, per-card surface/font/meter styling, **Save & Pin** for unpinned designs, rotation state preservation, and an unsaved-changes guard on Back.
  - **Settings Gear Off by Default**: Keep home-screen widgets clean; toggle the corner gear on per widget in Style Studio whenever you want 1-tap editing.

---

## Handy Tips & Controls

- **Long-press / Drag in Canvas**: Drag any card to move it, or grab the outer edge/corner handles to resize across columns and rows.
- **Arrange Smart Folder Grid**: Open **Vault → Smart Folders → Arrange Grid** on any folder, tap an app, and tap any cell (including empty spaces) to place or swap it.
- **Quick Media Control**: Tap anywhere on the Media card to pop up the floating Media Hub with full playback controls, source switching, and sleep timer.
- **Command Palette**: Pin the **Command Pill** widget or add the **RainDroid Command** Quick Settings tile for instant app/folder/math/note launch.

---

## Build & Verification

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for system invariants, database schema, and module boundaries.
