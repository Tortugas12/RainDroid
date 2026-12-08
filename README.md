# RainDroid (`v2.4.1`)

**A fast, polished home-screen Dashboard widget for Android — one unified Live-Preview Studio, 1:1 Glance-accurate editable themes, hybrid tap + drag card resizing, artwork-forward Media & 2D Quick Dock cards, and instant card-matched 120fps popups.**

---

## What's Inside

- **One Canonical Dashboard Widget (`FullDeckReceiver`)**:
  - One resizable **RainDroid Dashboard** widget in Android's picker backed by a single canonical config. Removing and re-adding the widget never loses your layout, and opening the app drops you straight into your **Live-Preview Dashboard Studio** with **250ms live auto-save** straight to your home screen.
- **Live-Preview Studio (`StudioWorkbench` + `Layout` / `Theme` / `Card` Tabs)**:
  - Your interactive live dashboard preview stays pinned right above (or beside on tablets/desktops) a clean 3-tab workbench:
    - **Layout:** Switch pre-made presets, add/drag/resize cards, adjust grid columns and rows, or tap **Pin Widget** in the top bar.
    - **Theme:** Pick from editable pre-made themes (with a **Modified** badge and 1-tap **Reset to Default**), tune separate **Outer Frame** vs. **Card Surface**, opacity, corner radius, 1dp specular rim, typography, meter style, and custom colors—updating the whole dashboard cohesively.
    - **Card:** Tap any card on the preview to resize it instantly with **1-tap size presets** (`1×1`, `2×1`, `2×2`, `4×1`, `4×2`, `4×3`) or **Width / Height `− / +` steppers**, configure its content (including inline **+ New Folder** and app picking/reordering for Quick Dock), and toggle an optional collapsed **Custom Look for This Card** with **Reset to Widget Theme** and **Apply Look to All Cards**.
- **Strict 1:1 Glance-Parity Styling (`ThemeModels`, `WidgetTileChrome`)**:
  - Every styling option in the Studio maps 1:1 to real Android Glance primitives (`Frameless`, `Frosted Glass` translucent + 1dp rim, `Solid Card`; `Sans`, `Mono`, `Serif`)—no Compose-only illusions that disappear on the home screen.
- **Instant Card-Matched Popups (`RainPopupShell`)**:
  - Tapping any card opens its detail/control popup (`CardDetailPopupActivity`, `MediaHubPopupActivity`, `DeckPopupActivity`, `CommandPaletteActivity`) with **zero 1-frame theme flash** (synchronous memory cache), a crisp **120ms scale+fade pop-in**, and colors, 1dp rim, corner radius, and font matched directly to the tapped card (with a 90% readability floor for frameless cards).
- **Artwork-Forward Media & Adaptive 2D Quick Dock (`MediaGlanceTile`, `FolderGlanceTile`)**:
  - **Media:** Full-bleed scrimmed album art on 2×2, full **Prev · Play/Pause · Next** controls on 2×2 and wide cards, and an edge-to-edge bottom progress bar.
  - **Quick Dock:** Adaptive 2D squircle app grid that fills card width and height (even on compact rows) with a sleek **`+N` / Deck** overflow tile in the final slot instead of a bulky `"Open Dock"` bar.

---

## Handy Tips & Controls

- **Two Ways to Resize Any Card:** Tap a card on the preview to select it—then either tap a quick size preset / `− +` stepper right at the top of the **Card** tab, or drag any of its 4 edge handles (Top, Bottom, Left, Right) or Bottom-Right corner handle. Bumped neighbors shift cleanly downward so your layout stays predictable.
- **Smooth Scrolling vs. Moving Cards:** Swipe normally over unselected cards to scroll a tall dashboard. Tap a card to select it and drag its body directly—or long-press any card—to move it to a new slot.
- **Zero-Save-Button Editing:** Open RainDroid and tweak anything—every drag, resize, slider, or theme change auto-saves and updates your home-screen widget live.
- **Editable Pre-Made Themes:** Pick a built-in theme in the **Theme** tab, customize its colors or opacity freely, and tap **Reset to Default** anytime to restore the original factory preset.
- **Quick Dock Setup Without Leaving the Studio:** Tap a Quick Dock card on the live preview, tap **+ New Folder** (or pick an existing folder), and add/remove/reorder apps right in the **Card** tab.
- **Preview Over Different Wallpapers:** Tap the wallpaper palette button in the Studio top bar to check readability over light, dark, or colorful backgrounds.

---

## Build & Verification

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for engineering invariants, database schema, and module boundaries.
