# iOS 27 Home Screen metrics

Measured on 2026-11-21 from the iOS 27.0 simulator, iPhone 18 Pro Max (440×956 pt, 3x), with `tools/ios-reference.sh`. The frames come from SpringBoard's accessibility tree (`docs/screens/light/*.txt`), so they are exact to 0.1 pt. They are not pixel guesses.

## How Orchard scales them
- Every length is iOS points × **s**, where s = screen width in dp ÷ 440.
- On the Pixel 10 Pro XL at its current display size (1080 px, 490 dpi → 352.7 dp), s = 0.80. Icons come out at 54.5 dp, about the same physical size as on the iPhone.
- Vertical positions are anchored the way iOS anchors them:
  - the grid hangs from the top safe area
  - the dock and pill sit on the bottom edge
  - the space left over goes between the grid and the pill
- Label text is 12 × s sp.

## Grid (4 × 6)
| Token | iOS pt | Note |
| --- | --- | --- |
| iconSize | 68 | the image; the hit frame is 72 × 94.7 |
| columnPitch | 100.77 | image lefts at 34.7, 135.7, 236.3, 337.0 |
| sideMargin | 34.85 | (440 − 3 × pitch − 68) ÷ 2, screen edge to the first icon image |
| rowPitch | 108.67 | image top 311.3 → 420.0 |
| gridTop | 94 − 62 = 32 below the safe area | safe-area top is 62 pt on the Pro Max |
| labelGap | 3 | image bottom to label top |
| labelHeight | 19.7 | one line, centered, ellipsis |
| labelFont | 12 pt, white, soft shadow | |

## Widgets
| Size | iOS pt | Rule |
| --- | --- | --- |
| Small 2×2 | 176.7 × 176.7 | width = columnPitch + iconSize + 2 × 3.97 |
| Medium 4×2 | 378 × 176.7 | the same rule over 4 columns, inferred: check in S-021 |
| Label under a widget | top at widget bottom + 3 | |
| Widget origin | (31, 94) | about 3.8 pt outside the first icon's image |

## Search pill and page dots
| Token | iOS pt |
| --- | --- |
| pill | 104 × 30 for "Rechercher": 16 pt padding, magnifying glass 11.3, 12 pt text |
| pillTop | 763.7, so 28 pt above the dock frame |
| page indicator | same place, 35 high; it replaces the pill in edit mode and while swiping |

## Dock
| Token | iOS pt | Source |
| --- | --- | --- |
| dock frame | 0, 821.7, 440 × 117.3 | element tree |
| platter | 406 × 117.3: inset 17 left, right and bottom, top at 821.7 (the dock frame) | rim scanned in dark/01-home.png |
| platter corner | continuous, radius about 30 (the curve spans about 46 pt) | rim scan |
| dock icon | 68 image in a 72 frame, no label | element tree |
| 2 apps | centers 172 and 268 (pitch 96), centered | element tree |
| 3 or 4 apps | the same 96 pitch, centered (4 apps: centers 76 to 364), inferred: check in S-005 | |
| dock icon bottom | 41.65 above the screen edge: icon centered in the dock frame | element tree |

## Edit mode
| Token | iOS pt |
| --- | --- |
| top buttons | 68 × 28 glass capsules at y = 19, x = 52.3 (left: edit menu) and 319.7 (right: ✓ Done) |
| delete badge | 26 pt circle, centered 3.3 pt inside the icon image's top-left corner |
| widget delete badge | the same, at the widget's top-left |
| page dots | glass capsule in place of the pill |

## Shapes
- App icon: continuous-corner ("squircle") rounded square, radius ≈ 0.2237 × size, with the corner curve starting 1.528 × radius from the corner (the UIBezierPath continuous curve). S-028 checks it pixel by pixel against the reference.
- Small widget: the same curve, with radius ≈ 22.4 % of 176.7 pt (inferred; check in S-024).

## Checked on the Pixel (S-002, 2026-11-21)
Orchard next to 01-home.png, both scaled to the same width (`tools/side-by-side.swift`):
- Column positions and the row pitch match to within 1 px at 540 px wide.
- The first row sits 2.6 dp lower than the scaled iOS row, because the Pixel's status bar is taller and the grid hangs from the safe area, as on iOS. This is accepted.
- Labels use the system font, regular weight, at 12 × s sp, ignoring the text size setting (iOS Home labels ignore Dynamic Type too).

## Still to measure
- Folder panel and App Library tiles (M2). The capture script didn't open the folder: `test08Folder` needs the right icon indices.
- Timings and springs (S-038).

## Folders (S-012, S-013)
Measured from `docs/screens/light/09-folder-closed`, `10-folder-open` and `10b-folder-edit` (iOS 27.0, iPhone 18 Pro Max).

| Token | iOS pt | Source |
| --- | --- | --- |
| folder icon | the 68 pt app icon shape, glass, no plate | 08-folder-forming |
| preview | 3 × 3 tiny icons, each 0.2 × icon (13.6), 0.05 × icon (3.4) apart, centered | screenshot, by eye |
| open panel | 333.5 × 376, left 53, top 289.5 (centered horizontally) | 10-folder-open, rim scan |
| panel corner | continuous, about 38 | rim scan |
| panel grid | 3 × 3 icons: first image at 32.5 from the panel's left and top, then the Home pitches (100.77 across, 108.67 down) | element tree |
| panel pages | 9 apps a page, page dots 17.5 above the panel's bottom | 10b-folder-edit |
| title | 34 pt bold, white, left at 77.4; its field 45.7, 209.7, 348.7 × 63.3 | element tree |
| title in edit mode | the field becomes a glass capsule with a clear button (22.3 pt) at its right | 10b-folder-edit |
| behind | the whole Home Screen blurred and dimmed, dock included | 10-folder-open |

## App Library (S-015, S-016)
Measured from `11-app-library` and `12-app-library-search`.

| Token | iOS pt | Source |
| --- | --- | --- |
| search field | 31, 94, 378 × 48 capsule: 32 below the safe area, like the grid | element tree |
| tiles | 176.7 square, 2 columns at x 31 and 232.3 (24.6 apart), first row at y 174 (32 below the field) | element tree |
| tile content | 12 pt padding, 4 slots of 72 (68 image) 8.7 apart: 3 large apps, the 4th slot a 2 × 2 of small ones | element tree |
| tile label | under the tile, 12 pt; row pitch about 220 (by eye) | element tree |
| search list | rows 72 high: icon 52 at x 29, label 17 pt at x 95, hairline from x 95 | 12-app-library-search |
| side index | A–Z then #, 11 pt semibold, right edge at 432 | 12-app-library-search |
| searching | the field shrinks to 303 and "Cancel" shows at x 350 | element tree |
