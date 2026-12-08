# RainDroid (`v2.3.0`)

**Rainmeter-inspired Bento Launchpad & Glance-to-Popup HUD for Android — instant-launch floating frosted-glass widgets, continuous dynamic card scaling, a 1-screen Quick Setup with direct 4-app Dock picking, and buttery 120fps Compose popups.**

---

## What's Inside

- **Compact Bento Launchpad Default (`BentoStatusBarGlanceTile` + `CommandPillTile`)**:
  - Clean 3-row frosted-glass layout with zero stacked-page clutter:
    - **Top Status Bar:** Crisp clock & date on the left with compact tappable pills for **Weather**, **Battery**, and **Unread Notifications** on the right.
    - **Middle Bento Row:** Top-aligned **Agenda** beside a rich **Media** card with soft album-art backdrop, circular Play/Pause, and progress bar.
    - **Bottom Command & Dock Bar:** Instant **Search / Command Palette** pill on the left with up to **4 direct-launch app icons** on the right.
- **Instant Direct-Intent Tap Launches (`WidgetDirectIntents`)**:
  - Every card, status pill, search bar, and dock app launches directly via `PendingIntent.getActivity` (`actionStartActivity`) instead of routing through a Broadcast → Coroutine round-trip—opening your Compose popups and apps immediately on One UI and Android 17.
- **Uniform Dynamic Card Scaling (`TileMetrics`)**:
  - Every Glance card computes its exact inner `(widthDp, heightDp)` pixel budget so typography, circular gauges, forecast strips, agenda rows, and notifications adapt smoothly to any resized card without clipping or stretching.
  - Notifications and Calendar align cleanly to the top; wide Media cards automatically expand to full **Prev / Play-Pause / Next** transport controls; Quick Dock uses crisp fixed-size icon tiles that never stretch a single item across the card.
- **1-Screen Quick Setup + Full Drag/Resize Layout Editor**:
  - Open any widget to configure presets, pick your **4 Dock Apps** directly inline (no Smart Folder detour required), and tune glass opacity on one screen—or switch to **Layout Editor** anytime to drag, rearrange, and resize cards freely.
- **Unified Floating Popups (`RainPopupShell`)**:
  - Media Hub, Smart Folder Deck (with 3rd-party `AppWidgetHost` support), Card Detail Popups (Clock & Timers, Calendar, Weather, Battery/Telemetry, Notes, Notifications, Focus Timer, Webhook), and Command Palette all share one cohesive frosted-glass Compose shell.

---

## Handy Tips & Controls

- **Instant 4-App Dock Setup**: Open **Widget Canvas → Quick Setup** and tap **+ Add App** to pin up to 4 favorite apps directly onto the bottom Command & Dock bar.
- **Resize & Rearrange Freely**: Switch to **Layout Editor** in the top toggle bar to drag cards or pull edge handles—every card automatically scales its content to fit cleanly.
- **Tap Any Status Pill**: Tap the Weather, Battery, or Notifications pill on the Bento Status Bar to jump straight into its full 120fps Compose popup.
- **Wide vs. Square Media**: Resize the Media card to full width for inline **Prev / Play-Pause / Next** controls, or keep it half-width for the sleek square album-backdrop Bento card.

---

## Build & Verification

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for engineering invariants, database schema, and module boundaries.
