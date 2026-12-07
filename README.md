# RainDroid (`v2.2.0`)

**Rainmeter-inspired Glance-to-Popup HUD canvas for Android — instant-response home-screen widgets with floating frosted-glass cards, specular 1dp rims, reliable stacked paging, responsive Quick Dock launcher strips, live media controls, and a unified floating popup experience.**

---

## What's Inside

- **Instant Awaited Widget Refreshes & Reliable Tap Dispatch**:
  - Every widget tap (Media Play/Pause, stacked page switches, checklist toggles, Focus Timer, Sleep Timer, Quick Dock expansion, and Webhooks) awaits its widget redraw before the broadcast finishes — eliminating stalled refreshes and delayed command bursts on One UI and Android 17.
  - Stacked slots render strictly their active page module (zero `ViewFlipper` cross-wiring), so tapping a switched Calendar card always opens Calendar and never leaks a hidden card's popup.
  - Digital Clock tiles bind a direct tap target across the entire clock surface so tapping the time or date opens **Clock & Timers** immediately.
- **Floating Frosted-Glass HUD Defaults & One-Tap Canvas Reset**:
  - The default **Frosted Glass Deck** floats translucent glass cards directly over your wallpaper: 50/50 centered Clock & Weather, full-width live Media bar, 50/50 Calendar & glowing Battery Ring, and a full-width Quick Dock strip.
  - Already have a pinned widget? Open **Widget Canvas → Grid → Reset to Default Layout** to apply the updated layout cleanly without re-pinning, while still customizing any card size or data option freely.
- **Responsive Slot-Aware Cards (`TileSizeClass`)**:
  - Every card adapts typography, icon sizing, and row density to its exact `(slotWidthDp, slotHeightDp)` tier (`Compact` / `Standard` / `Tall` × `Narrow` / `Medium` / `Wide`) whenever you resize cards or drag launcher widget handles — while strictly respecting your per-card Data toggles (like Weather's **Show 3-Day Forecast**).
- **Refined Quick Dock (`SMART_FOLDER`)**:
  - **Launcher Strip Mode**: Renders larger direct-launch app icon tiles cleanly above a sleek compact **`Open Dock`** bar at standard and tall slot heights, and automatically collapses to the single-row **`Open Dock`** button if shrunk to a tight `< 72dp` row.
  - **Open Dock Button Mode**: Dedicated sleek single-row **`Open Dock`** button.
- **Live Media Card & Unified Floating Popups (`RainPopupShell`)**:
  - **Media Card**: Displays album artwork, track title/artist, active source/status pill, and an inline circular **Play/Pause** button; tap the card body to open **Media Hub**.
  - **Cohesive Popups**: Media Hub, Smart Folder Deck, Card Detail Popups (Clock & Timers, Calendar with direct **Grant Access**, Weather, Battery/Telemetry, Notes, Notifications, Focus Timer, Webhook), and Command Palette all share one theme-aware frosted-glass shell.

---

## Handy Tips & Controls

- **Switch Stacked Pages**: Tap `<` or `>` on the bottom pager dock to flip stacked cards cleanly while non-stacked cards stay anchored.
- **Reset an Existing Widget**: Open the Canvas Editor for any pinned widget, tap **Grid → Reset to Default Layout**, tweak sizes if desired, and tap **Save**.
- **Resize Without Losing Data Controls**: Drag card handles in the Canvas Editor or resize the widget on your home screen — card content scales smoothly while honoring per-card switches in **Style Studio → Data**.
- **1-Tap Media & Clock**: Tap the circular Play/Pause button on Media for instant playback control, tap the track area for **Media Hub**, or tap anywhere on the Digital Clock card for **Clock & Timers**.
- **Grant Calendar Access in Place**: Tap Calendar when permission isn't granted and tap **Grant Calendar Access** directly inside the popup for an instant widget refresh.

---

## Build & Verification

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for engineering invariants, database schema, and module boundaries.
