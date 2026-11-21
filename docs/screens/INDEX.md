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

## To capture (S-002, through a springboard UI test, since this Xcode has no Simulator.app)
- 03 edit mode (jiggle, "–" badges, Edit/Done)
- 04 the wallpaper long-press menu
- 05 the Customize sheet in each look
- 06 a folder, closed and open
- 07 App Library, then its search list
- 08 the widget gallery
- 09 Edit Pages
- 10 app open/close recordings (`simctl io recordVideo`)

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
