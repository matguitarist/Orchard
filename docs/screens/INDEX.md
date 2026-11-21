# Reference screens: iOS 27 home screen

Captured from the iOS 27.0 simulator (iPhone 18 Pro Max, French) with `xcrun simctl io … screenshot`.
Describes structure and behavior only. Take no Apple icon, wallpaper or text. The PNGs stay out of git.

## 01-home.png
Page: Home, page 1, light. Reached from: unlock.
Layout:
- status bar
- 2 small widgets (Maps, Calendar) on row 1, each with a label under it
- 2 rows of 4 apps
- empty space
- "Rechercher" glass pill above the dock
- dock: a glass platter inset from the sides with large continuous corners, holding 2 apps, centered

Elements: icon (continuous-corner squircle, about 67 pt), label (about 12 pt, white, shadow), widget (2×2, about 176 pt), search pill, dock.
Actions: tap opens the app; long-press opens the context menu or edit mode; swipe sideways changes the page; tap the pill opens search.
Notes: the dock's glass bends the wallpaper lines at its edges (lensing).

## 02-home-dark.png
Page: Home, dark appearance. Same layout. The wallpaper switches to its dark version, the Calendar widget turns dark, and the glass gets darker. App icons stay in the Default look.

## Captured by tools/ios-reference.sh (docs/screens/light/ and dark/)
Each PNG has a .txt beside it: SpringBoard's element tree, with frames in points. The measurements are in docs/METRICS.md.

### 03-icon-menu
Long-press on a widget stack.
- Above the menu: a row of size choices (S, M, L, XL).
- Glass menu: "Modifier « Calendrier »", "Modifier la pile", "Modifier l'écran d'accueil", "Supprimer la pile" (red).
- A keyboard tip sheet happened to open at the bottom; ignore it.

### 04-edit-mode
- Every item jiggles, with a "–" badge on its top-left.
- Top left: a glass capsule with a wallpaper/brush glyph (the edit menu). Top right: a glass capsule with ✓ (Done).
- Page dots, also in a glass capsule, replace the search pill.
- Widgets get a resize handle at their bottom-right corner.

### 05-edit-menu
The top-left button opens a glass menu: Ajouter un widget, Personnaliser, Modifier le fond d'écran, Modifier les pages.

### 06-customize
A bottom glass sheet titled "Personnaliser", with 4 looks: Par défaut, Sombre, Transparent, Teinté. The previews are glyphs on tiles, and the selected look sits in a capsule. Customize opens on the normal Home Screen, not in edit mode.

### 07-widget-gallery
A bottom sheet with a search field ("Rechercher des widgets") and a list of apps, each with its icon and name, sorted A to Z.

### 08 to 10 folder
Not captured: test08Folder dragged the wrong items. Fix the icon indices before M2.

### 11-app-library
- Search field at the top ("Bibliothèque d'apps"), as a glass capsule.
- Category tiles in 2 columns, on glass. A tile with fewer than 4 apps shows them large. A full tile shows 3 large icons and a 2×2 mini grid.
- Category name under each tile.
- The wallpaper is blurred behind the whole page.

### 12-app-library-search
Search field focused: the A–Z list. Checked again in S-016.

### 13-wallpaper-press
Long-press on the wallpaper: goes straight into edit mode (same as 04).

## Navigation map
- Home pages ← swipe → App Library (last page on the right)
- Swipe down → Search (Later)
- Long-press → Edit Home Screen → Add Widget / Customize / Edit Pages

## Command map
- Long-press an icon: app shortcuts, Edit Home Screen, Remove App
- Long-press the wallpaper: Add Widget, Customize, Edit Wallpaper, Edit Pages
- Edit mode: Done, "–" on each item

## Data model guess
- Page: items
- Item: app, folder or widget, plus cell and span
- Folder: title, app pages
- Widget: kind, size (S/M/L/XL)
- Appearance: look, light/dark, tint hue and saturation, icon size
