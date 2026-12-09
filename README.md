# RainDroid (`v2.6.0`)

**A fast, responsive home-screen Dashboard widget for Android — featuring One UI Glass hollow-stroke frosted cards, a 1:1 Live-Preview Studio, custom icons for web/deep-link shortcuts, an auto-sizing folder-only Quick Dock, and instant card-matched 120fps popups.**

---

## What's Inside

- **One UI Glass & Crisp Hollow-Stroke Borders (`BuiltInSkinPacks`, `WidgetTileChrome`)**:
  - New **One UI Glass** skin pack modeled on Samsung One UI Quick Settings—smoky dark-slate translucent glass, crisp white typography, 24dp pill corners, and a razor-sharp 1dp top-lit specular border with zero milky washout.
  - True hollow-stroke borders work across every theme and toggle globally with the **Card Outlines (1dp Border)** switch in the **Theme** tab.
- **Auto-Sizing Folder-Only Quick Dock (`FolderGlanceTile`, `DeckPopupActivity`)**:
  - The Quick Dock card automatically arranges its `(cols × rows)` icon grid to fit whatever size you resize it to (2×2, 3×2, 3×3, 4×1, and more) in your exact folder order—no manual max-slot tweaking required.
  - A clean right-side **Dock** button is always visible, and tapping anywhere on the card opens your Smart Folder popup where you launch apps, custom links, and hidden widgets.
- **Custom Link Icons & Shortcut Editor (`FoldersVaultScreen`, `ShortcutIconStore`)**:
  - Customize any web or deep-link shortcut in **Folders & Vault** (both when creating and editing) with **22 built-in vector icons**, a **custom gallery image**, or a **1-tap website favicon fetch**—cached locally for instant offline rendering on both the widget and the Dock popup.
- **1:1 Live-Preview Studio & Theme-Safe Card Layout Controls (`InteractiveGridCanvas`, `StudioCardTab`, `StudioThemeTab`)**:
  - Preview your translucent cards over a soft wallpaper-style gradient backdrop with 1:1 layouts for Telemetry, Notes, Notifications, Media, and Quick Dock.
  - Adjust per-card **Text Size**, **Meter Style**, and **Text Alignment** without locking the card into a custom style—switching global themes updates colors, glass, and outlines while keeping your per-card layout choices intact.
- **One Canonical Dashboard Widget & Unified Dynamic Scaling (`FullDeckReceiver`, `TileSizeClass`)**:
  - Single resizable **RainDroid Dashboard** widget backed by one canonical config with 250ms live auto-save, live One UI resize reconciliation, direct `PendingIntent` taps, and zero-flash card-matched popups across all 16 cards.

---

## Handy Tips & Controls

- **Try One UI Glass:** Open the **Theme** tab, tap **One UI Glass**, and use **Card Outlines (1dp Border)** or the **Opacity** slider to dial in the exact translucency for your wallpaper.
- **Customize Link Icons Anytime:** In **Folders & Vault → Shortcuts**, tap the edit icon on any custom link to pick a built-in vector icon, choose an image from your gallery, or tap **Fetch Site Icon** to grab a site's favicon automatically.
- **Resize Your Quick Dock Freely:** Resize a Quick Dock card to 2×2, 3×2, or 4×1 in Studio or on your home screen—it automatically fills the grid with your folder's top items in order alongside the always-ready **Dock** button.
- **Tweak Text Size or Meters Without Breaking Global Themes:** Select any card in the **Card** tab to adjust its **Text Size**, **Alignment**, or **Meter Style** directly—then switch global themes freely in the **Theme** tab without losing those settings.
- **Tap Anywhere on Media for Full Controls:** Use Prev, Play/Pause, or Next right on the card, or tap anywhere else on the Media card to pop open the full **Media Hub**.

---

## Build & Verification

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for engineering invariants, database schema, and module boundaries.
