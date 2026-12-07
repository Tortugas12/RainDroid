# RainDroid (`v2.1.0`)

**Rainmeter-inspired Glance-to-Popup HUD canvas for Android — ultra-responsive home-screen widgets with frosted-glass 1dp rim borders, a single global bottom page switcher with directional slide transitions, responsive slot-aware cards, an upgraded Quick Dock launcher, and a unified floating popup experience.**

---

## What's Inside

- **Instant-Response Reactive Widget Engine**:
  - Layout edits, stacked page flips, media state changes, calendar permission grants, and folder updates reflect immediately on your pinned home-screen widgets without waiting for Glance session timeouts.
  - Dedicated per-archetype Glance widget classes and serialized per-widget sync ensure every placed widget stays in sync across all 4 archetypes.
- **Global Bottom Page Switcher & Directional Slide Transitions**:
  - Stack up to 3 cards inside any grid slot — whenever a widget contains stacked slots, a single full-width **`[ < ]   • •   [ > ]`** pager dock appears automatically at the bottom of the widget (and hides completely when no cards are stacked).
  - Non-stacked cards (like Clock or Quick Dock) stay anchored in place while stacked cards transition smoothly via directional `ViewFlipper` slides. Shorter stacks clamp cleanly on higher pages, and `<` / `>` wrap around.
- **Responsive Slot-Aware Cards (`TileSizeClass`)**:
  - Every card reads its exact slot dimensions (`Compact` / `Standard` / `Tall` × `Narrow` / `Medium` / `Wide`) when you resize the widget on your launcher, scaling typography and layout density cleanly without clipping — while always honoring your per-card Data toggles (such as **Show 3-Day Forecast** on Weather).
- **Refined Quick Dock (`SMART_FOLDER`)**:
  - **Launcher Strip Mode (Option A)**: Displays your direct-launch app icons cleanly above a full-width horizontal **`Open Dock`** button (matching the compact button style with tinted folder badge and chevron), and auto-collapses to the compact single-row **`Open Dock`** button if you shrink the slot to a tight 1-row height.
  - **Open Dock Button Mode**: Dedicated sleek single-row **`Open Dock`** button.
- **Live Media Card & Unified Floating Popups (`RainPopupShell`)**:
  - **Media Card**: Shows album art, track metadata, source/status pill, and an inline circular **Play/Pause** button right on the home screen; tap the card body to open **Media Hub**.
  - **Cohesive Popups**: Media Hub, Smart Folder Deck, Card Detail Popups (Clock, Calendar with direct **Grant Access**, Weather, Battery/Telemetry, Notes, Notifications, Focus Timer, Webhook), and Command Palette all share one unified frosted-glass shell that adapts to your active theme.
- **Full Themeability**:
  - Every 1dp glass rim border, glowing circular gauge halo, inline Media Play/Pause button, Quick Dock badge, bottom pager dock, and popup adapts dynamically to all built-in Skin Packs, Custom Theme Studio colors, Follow System, Album Adaptive, Wallpaper Chameleon, and Frameless mode.

---

## Handy Tips & Controls

- **Switch Stacked Pages**: Tap the large `<` or `>` buttons on the bottom pager dock to slide stacked cards forward or backward while pinned cards stay put.
- **Resize Freely on Your Launcher**: Drag your launcher's widget handles — RainDroid reserves the bottom pager height first and adapts each card's layout to its exact slot size.
- **Keep Full Control Over Card Data**: Resizing a card larger unlocks room for optional sections, but per-card Data switches in Style Studio (like Weather's **Show 3-Day Forecast** or Quick Dock's **Max Direct Apps**) are always respected.
- **1-Tap Media Control**: Tap the circular Play/Pause button on the Media card to pause or resume immediately, or tap the artwork/title/pill to open the full **Media Hub**.
- **Grant Calendar Access in Place**: Tap the Calendar card when permission isn't granted yet and tap **Grant Calendar Access** directly inside the popup — the home-screen card refreshes immediately.

---

## Build & Verification

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for system invariants, database schema, and module boundaries.
