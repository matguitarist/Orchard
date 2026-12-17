# Orchard stories

The source for the "Orchard Roadmap" project in Thimble. Format: one action per story. Every acceptance line names how it's checked:
- [unit] unit test
- [self] in-app self-test
- [snap] screenshot compared with the reference
- [live] on the Pixel
- [manual] checked by hand

Reference screens: docs/screens/INDEX.md. Research: docs/research/launcher.md.

## M1 Home (0.1)
A Home Screen that can replace the Pixel Launcher for a day.

### S-001 Make Orchard the home app
As the user, I install Orchard, open it once, and it asks to become my home app.
Screens: onboarding, home
Depends: none
Acceptance:
- [live] The system dialog for the home role appears. After I accept, the Home button opens Orchard.
- [live] A probe reads the wallpaper with "All files access" granted and draws it behind the grid. When access is refused, a tinted fallback shows instead.
- [unit] The manifest declares the HOME and DEFAULT categories, singleTask, and EXPAND_STATUS_BAR.
UX:
- Flow: First launch → one welcome card "Use Orchard as your Home Screen" → Set as Home app opens the system role dialog → Home Screen. A second card "Show your wallpaper through the glass" leads to Allow, then Not now.
- Surface: full-screen welcome, shown once (a long, self-contained first-run task)
- States: role refused: the card stays, with "Orchard is not your Home app yet." Glass refused: tinted glass and a row in Settings to allow it later.
- Words: "Set as Home app" / « Définir comme app d'accueil »; "Allow" / « Autoriser »; "Not now" / « Plus tard »
- Access: TalkBack reads each card's title and button. Buttons are at least 48 dp.
Status: done 2026-11-21. The tinted fallback is checked on the Pixel: with All files access off, the dock and pill turn into tinted platters in light and dark, and the frost comes back when access returns. The refused path is checked with the `.debug` copy, which doesn't hold the role: Cancel in the system dialog, or back, keeps the card with "Orchard is not your Home app yet." in English and French, and the `.test` copy keeps the Home role.

### S-002 Match the iOS 27 metrics
As the user, I see a grid with the same proportions as iOS 27 on my 6.8" screen.
Screens: home
Depends: none
Acceptance:
- [snap] The spacing tokens (icon, column and row pitch, top inset, pill and dock position) are measured from simulator screenshots and kept in docs/METRICS.md.
- [snap] The Orchard home and the iOS reference, scaled to the same width, line up within 2 dp per cell.
- [manual] The missing reference screens (edit mode, folder, App Library, Customize) are captured into docs/screens.
Status: done 2026-11-21

### S-003 See my apps on Home pages
As the user, I see every app in a 4×6 grid of squircle icons with labels, spread over pages.
Screens: home
Depends: S-001, S-002
Acceptance:
- [unit] The first launch puts the Pixel Launcher's dock apps in the dock and fills the pages in label order. A new install goes to the first free cell.
- [unit] An uninstalled app disappears. An app from a work profile shows the briefcase badge.
- [snap] Labels are one line with an ellipsis, white with a soft shadow, in light and dark, in English and French.
UX:
- Flow: Home → pages are already filled → nothing to set up
- States: no apps on a page: the page is removed when edit mode ends
- Words: labels are the apps' own names
- Access: TalkBack reads the label and "work" for work apps; a double-tap opens the app
Status: done 2026-11-21. Orchard can't read the Pixel Launcher's database, so the first dock is built from the same defaults the Pixel dock comes from: phone, messages, browser, camera (DockDefaults). On the owner's Pixel it gives Phone, Messages, Firefox, Camera, the same as the Pixel Launcher's hotseat in `dumpsys`. Pages left empty by an uninstall are removed at once, since there's no edit mode yet.

### S-004 Open an app from its icon
As the user, I tap an icon and the app grows out of it.
Screens: home
Depends: S-003
Acceptance:
- [live] The app opens with the system's open animation within 350 ms. The icon dims while pressed.
- [live] An app that is disabled or suspended shows the system message and doesn't crash.
Status: done 2026-11-21. Android 17 ignores a launcher's scale-up, clip-reveal and custom launch animations (docs/research/launcher.md), so apps open with the system's animation, which takes about 155 ms. Growing the app out of its icon is left for S-038.

### S-005 Use the glass dock
As the user, I keep up to 4 apps in a glass dock that stays still while pages slide.
Screens: home
Depends: S-001, S-003
Acceptance:
- [snap] The dock platter matches the reference size, inset and corner. It is frosted from Orchard's own wallpaper copy, which moves with the page offset.
- [live] Frame time stays under 8.3 ms while swiping pages with the glass on (macrobenchmark on the Pixel).
- [snap] With battery saver or without wallpaper access, the dock is a tinted platter.
Status: done 2026-11-21. The platter, frost and fallback are built (GlassPlatter), checked in light and dark and in battery saver. The frost pans with the wallpaper copy (S-006). Frame time is measured by a macrobenchmark of the release build (R8 on) on the Pixel (`tools/benchmark-android.sh`, PageSwipeBenchmark): 5 runs of 6 page swipes each, frosted and tinted. Frosted, CPU time per frame is 5.6 ms at the median, 7.0 ms at P90 and 7.9 ms at P95, under the 8.3 ms budget; P99 is 15.8 ms, so about 1 frame in 100 misses its deadline (frame overrun P99 +2.7 ms). Tinted is the same within noise (5.5 / 7.1 / 7.9 / 16.6 ms): the glass costs nothing measurable, and the slow 1% are elsewhere.

### S-006 Swipe between pages
As the user, I swipe sideways to change the page, and the pill above the dock turns into page dots while I swipe.
Screens: home
Depends: S-003
Acceptance:
- [live] Pages follow the finger and settle with an iOS-like spring. Swiping past the first page bounces back.
- [snap] At rest the pill shows "Search"; while swiping it shows one dot per page. M1 has no search, so tapping the pill is a no-op.
- [unit] The wallpaper offset steps match the page count.
UX:
- Flow: Swipe → page follows → release settles; tap the dots to jump a page
- Surface: inline
- Words: pill "Search" / « Rechercher »; TalkBack "Page 2 of 3" / « Page 2 sur 3 »
- Access: page dots are adjustable with TalkBack swipes up and down
Status: done 2026-11-21. The pages settle with a critically damped spring and pull with UIScrollView's rubber band (RubberBandOverscroll). The Home button goes back to page 1, as on iOS. Orchard's wallpaper copy pans one step per page and the glass follows it. Dot size and spacing are by eye; S-007's edit-mode shots will measure them.

### S-007 Move apps in edit mode
As the user, I long-press an icon, choose Edit Home Screen, and drag apps between cells, pages and the dock.
Screens: home-edit
Depends: S-003, S-005
Acceptance:
- [snap] In edit mode, icons jiggle, a "–" badge shows on each, and Edit and Done appear at the top.
- [live] Dragging past a screen edge for 600 ms moves to the next page, adding a new page if needed. Other icons slide aside with a spring.
- [unit] The layout is saved after every drop and survives a force-stop and a reboot.
UX:
- Flow: Long-press an icon → menu → Edit Home Screen (or keep holding for 1 s) → drag → Done, or tap the wallpaper
- Surface: inline mode on the Home Screen; the long-press menu is a glass context menu
- States: a full page pushes the last item to the next page; a full dock refuses the drop with a bounce
- Words: "Edit Home Screen" / « Modifier l'écran d'accueil »; "Done" / « OK »
- Access: TalkBack custom actions "Move to page…" and "Move to dock"; Reduce Motion stops the jiggle
Status: done 2026-11-21. A long press on the wallpaper also starts edit mode, as on iOS 27 (13-wallpaper-press). The Edit button opens the edit menu (Add Widget, Customize, Edit Pages, Settings), greyed until each exists. Layout saving is checked on the Pixel (force-stop); the move rules are unit-tested (MoveTest). While icons jiggle, `uiautomator dump` can't get an idle screen, so checks tap by coordinates.

### S-008 Remove an app from the Home Screen
As the user, I tap the "–" on an app and choose to take it off the page or uninstall it.
Screens: home-edit, remove-dialog
Depends: S-007
Acceptance:
- [snap] The glass alert offers "Remove from Home Screen", "Uninstall", and "Cancel".
- [unit] Remove from Home Screen keeps the app in the App Library. Uninstall opens the system uninstall dialog.
UX:
- Flow: Edit mode → "–" → alert → Remove from Home Screen / Uninstall / Cancel
- Surface: dialog naming the action (Uninstall can't be undone)
- Words: "Remove “Maps”?" / « Retirer « Plans » ? »; "Remove from Home Screen" / « Retirer de l'écran d'accueil »; "Uninstall" / « Désinstaller »; "Cancel" / « Annuler »
- Access: the "–" badge has a 48 dp touch target and reads "Remove Maps"
Status: done 2026-11-21. Apps built into the phone (FLAG_SYSTEM) get no Uninstall row. Apps taken off are kept in layout.db (off_home, schema 2) so reloads don't put them back, until the App Library (S-014) shows them. Checked on the Pixel: remove, force-stop and reload, and the system uninstall dialog (cancelled).

### S-009 Swipe home into the icon
As the user, I swipe up in an app and the app window shrinks back into its icon.
Screens: home
Depends: S-004
Acceptance:
- [live] With gesture navigation, the GestureNavContract callback lands the window on the icon's bounds on Android 17. If it doesn't, the result is written in the research file.
- [live] Tested with Notification Access on and off, with no stutter over 16 ms.
Status: done 2026-11-21 with a finding. Android 17 sends the contract and Orchard answers in 6 ms with the icon's bounds, but QuickStep keeps its own shrink-and-fade (docs/research/launcher.md). Notification Access doesn't exist yet in Orchard, so that line waits on it. Also, Home from an app now keeps the page that was showing.

### S-010 Open notifications with a swipe down
As the user, I swipe down anywhere on a page and the notification shade opens.
Screens: home
Depends: S-003
Acceptance:
- [live] A downward fling on a page expands the shade on Android 17. If the reflection call fails, a fallback hint is logged.
Status: done 2026-11-21. StatusBarManager.expandNotificationsPanel by reflection works on the Pixel 10 Pro XL with Android 17 (no hidden-API warning). A move counts as a swipe down when it's mostly vertical (dy at least twice dx); sideways swipes still turn pages. Off in edit mode.

### S-011 Open Orchard Settings
As the user, I long-press the wallpaper, choose Settings, and see grouped settings like iOS.
Screens: home-menu, settings
Depends: S-001
Acceptance:
- [snap] The long-press menu shows Add Widget, Customize, Edit Pages and Settings (greyed until each exists).
- [snap] Settings has grouped inset lists (Home app, Wallpaper access, Language, About) in light and dark, in English and French.
- [unit] Language offers System, English, Français.
UX:
- Flow: Long-press the wallpaper (edit mode) → Edit button → glass menu → Settings → back gesture returns home. This follows iOS 27, where the wallpaper long-press opens edit mode (S-007).
- Surface: screen (a place people come back to)
- States: not the home app: a top row "Set Orchard as Home app"
- Words: "Settings" / « Réglages »; "Language" / « Langue »; "Wallpaper access" / « Accès au fond d'écran »
- Access: every row is 48 dp or more and reads its value
Status: done 2026-11-21. Settings opens from the edit menu's Settings row and closes with back, Done, or the Home button. Language uses Android's per-app locale (LocaleManager, res/xml/locales_config.xml), so Android's own per-app language page lists Orchard too. Checked on the Pixel in dark French and light English.

## M2 Organize (0.2)
Folders, the App Library, and app shortcuts.

### S-012 Make a folder by dropping one app on another
As the user, in edit mode I hold an app over another and a folder forms.
Screens: home-edit, folder
Depends: S-007
Acceptance:
- [live] Hovering for 400 ms grows the target into a folder outline. Dropping makes a folder named after the shared category.
- [snap] The folder icon shows a 3×3 preview on glass.
- [unit] A folder left with one app turns back into that app.
Status: done 2026-11-21. Holding an app over another's middle outlines it after 400 ms; near an icon but off its middle nothing moves, and the others move aside only after the finger rests 220 ms, so a slow approach doesn't push the target away. The name comes from shared/categories.json, then Android's app category. Checked on the Pixel: Booking.com on Boutique Amazon made « Shopping et cuisine », light and dark, English and French.

### S-013 Open a folder
As the user, I tap a folder and it zooms open into a glass panel with its apps.
Screens: folder
Depends: S-012
Acceptance:
- [snap] The panel matches the reference size and 3×3 grid, with pages of 9 and a title above.
- [live] Opening and closing spring from the folder icon. Tapping outside closes it.
Status: done 2026-11-21. In edit mode the panel's apps jiggle and reorder; dragging one past the panel's edge closes it and carries the app onto the Home Screen. Checked on the Pixel in light and dark, English and French.

### S-014 Rename a folder
As the user, in edit mode I tap a folder's title and type a new name.
Screens: folder
Depends: S-013
Acceptance:
- [unit] An empty name falls back to the category name. The name is saved.
Status: done 2026-11-21. In edit mode the title is a field with a clear button; the name is saved on Done or when the folder closes. Checked on the Pixel: renamed to « Achats ».

### S-015 Browse the App Library
As the user, I swipe past the last page and see every app in category tiles.
Screens: app-library
Depends: S-003
Acceptance:
- [snap] Suggestions and Recently Added come first. Each tile has 3 large icons and a 2×2 mini grid, on glass.
- [unit] Categories come from ApplicationInfo.category plus a package map in shared/categories.json.
Status: done 2026-11-21. The App Library is the page past the last one, out of reach in edit mode; the dock and the pill fade and the wallpaper blurs as it slides in. Suggestions are the four apps opened last from Orchard (counted on the phone only); Recently Added covers 30 days. Categories the owner uses most come first. Tapping a tile's small icons opens all its apps. Checked on the Pixel in light and dark, English and French.

### S-016 Search the App Library
As the user, I tap the search field and get every app A–Z, filtered as I type.
Screens: app-library-search
Depends: S-015
Acceptance:
- [unit] Matching ignores accents and case, and also matches the start of each word.
- [snap] The list has letter sections and a side index in English and French.
Status: done 2026-11-21. Tapping the field opens every app A–Z under letter headings, with an A–Z and # index on the right; typing matches the start of the name, of any word, or the initials, without case or accents (« ecou » finds Écouteurs). The search key opens the first result; Cancel, Back and Home close the list. Checked on the Pixel in light and dark, English and French.

### S-017 Change an app's category
As the user, I long-press an app in the App Library and choose another category.
Screens: app-library
Depends: S-015
Acceptance:
- [unit] The choice survives an app update and a reboot.
Status: done 2026-11-21. A long press on an app in the App Library or its search list opens a glass menu of the categories, the current one checked; picking one moves the app at once. The choice is kept by package, so it covers both profiles and every update, and is saved on the phone. Checked on the Pixel: Calculatrice moved to Jeux and stayed there after a force-stop; light and dark, English and French.

### S-018 Use app shortcuts from the long-press menu
As the user, I long-press an app and pick one of its shortcuts.
Screens: home-menu
Depends: S-007
Acceptance:
- [live] Static and dynamic shortcuts appear above the system actions, with their icons.
- [unit] Pinned shortcuts dropped on a page are saved as items.
Status: done 2026-11-21. A long press on an app lists up to four of its shortcuts (from its manifest first, then the ones it added), each with its icon, above Edit Home Screen. An app that asks to pin a shortcut gets Orchard's card (Add to Home Screen, Cancel); the shortcut lands in the first free cell, opens like an app, moves in edit mode, and its "–" takes it off and unpins it. Saved in layout.db (version 4). Checked on the Pixel with Chrome: its two shortcuts in the menu, a page pinned from Chrome, opened, then removed; light and dark, English and French.

### S-019 Choose where new apps go
As the user, I choose whether new apps go to the Home Screen or only to the App Library.
Screens: settings
Depends: S-011, S-015
Acceptance:
- [unit] "App Library only" keeps new apps off the pages.
Status: done 2026-11-21. Settings › New Apps: Add to Home Screen (the default) or App Library Only. It applies to apps installed from then on; the first launch still fills the pages. Checked on the Pixel: the choice is kept after a force-stop; light and dark, English and French. Not checked with a real install on the Pixel (NewAppsTest covers it), to keep other apps off the owner's phone.

### S-020 Edit pages
As the user, I hide or reorder Home pages from a page overview.
Screens: edit-pages
Depends: S-007
Acceptance:
- [snap] Page thumbnails with checkmarks. Hidden pages keep their layout and come back when checked.
Status: done 2026-11-21. Edit menu › Edit Pages shows every page three across with a check under it; unchecking hides a page (it keeps its icons, the pager and dots skip it, new apps and moves stay off it), and a long press then a drag reorders. Done, Back, Home or a tap on the background apply it. Hidden pages come after the shown ones and come back at the end when checked. Saved in layout.db (version 5). Checked on the Pixel: page 8 hidden and page 7 moved first, kept after leaving edit mode, then put back; light and dark, English and French.

## M3 Widgets (0.3)
Android widgets and Orchard's own, in iOS sizes.

### S-021 Add an Android widget from the gallery
As the user, I tap Add Widget and pick a widget and a size.
Screens: widget-gallery
Depends: S-011
Acceptance:
- [live] The gallery lists the widget providers with previews. Adding binds the widget, opens its configure screen when it has one, then places it.
- [unit] Spans snap to S 2×2, M 4×2, L 4×4 and XL 4×6.
Status: done

### S-022 Resize a widget
As the user, in edit mode I drag a widget's corner and it snaps to the next iOS size.
Screens: home-edit
Depends: S-021
Acceptance:
- [live] Neighbors move aside. The new size is saved and sent to the widget.
Status: done

### S-023 Remove a widget
As the user, I tap the "–" on a widget and it goes away.
Screens: home-edit
Depends: S-021
Acceptance:
- [unit] The appWidgetId is deleted from the host.
Status: done

### S-024 Glass frame for widgets
As the user, I see widgets in a continuous-corner frame, and in the Clear look they turn see-through.
Screens: home
Depends: S-021
Acceptance:
- [snap] The frame clips the widget to the squircle. In the Clear look, it is glass behind a transparent widget.
Status: done

### S-025 Use the built-in Clock widget
As the user, I add Orchard's clock in S or M.
Screens: home
Depends: S-021
Acceptance:
- [snap] An analog face (S) and a digital time with date (M) follow the reference layout.
Status: done

### S-026 Use the built-in Calendar widget
As the user, I add Orchard's calendar in S or M and see today's events.
Screens: home
Depends: S-021
Acceptance:
- [live] Reads CalendarContract after the person grants calendar access. Updates on changes.
- [snap] Matches the day/date/events layout of the reference in light and dark.
Status: done

### S-027 Stack widgets
As the user, I drop a widget on another of the same size and swipe through them.
Screens: home
Depends: S-021
Acceptance:
- [live] Vertical swipe with dots on the side. The stack is saved.
Status: done

## M4 Icons (0.4)
Shapes, icon packs and looks, in one pipeline.

### S-028 Choose an icon shape
As the user, I pick Squircle, Circle, Rounded square or Teardrop and every icon changes.
Screens: customize
Depends: S-003
Acceptance:
- [unit] The squircle is the continuous-corner superellipse measured from the reference (docs/METRICS.md).
- [snap] All four shapes on the same set of apps, light and dark.
Status: done

### S-029 Put old icons on a plate
As the user, I see icons without an adaptive layer shrunk onto a plate in the chosen shape.
Screens: home
Depends: S-028
Acceptance:
- [unit] The plate color comes from the icon's edge pixels. No white border shows around icons (a clone complaint).
Status: done

### S-030 Apply an icon pack
As the user, I pick an installed icon pack and the apps it covers switch to its icons.
Screens: customize, icon-packs
Depends: S-028
Acceptance:
- [unit] Reads appfilter.xml from res/xml, res/raw or assets. Finds packs through org.adw.launcher.THEMES and com.novalauncher.THEME.
- [unit] Apps the pack doesn't cover get iconback, iconmask, iconupon and scale, or keep their own icon on the shape (a setting).
Status: done

### S-031 Change one app's icon
As the user, I long-press an app, choose Edit Icon, and pick an icon from any pack.
Screens: icon-picker
Depends: S-030
Acceptance:
- [unit] The per-app choice beats the pack and survives a pack change.
Status: done

### S-032 Choose a look
As the user, I open Customize and choose Default, Dark, Clear or Tinted, with Light, Dark or Auto.
Screens: customize
Depends: S-028
Acceptance:
- [unit] Dark darkens the plate and keeps the glyph. Tinted uses the monochrome layer, or a generated one, times the tint. Clear puts a white glyph on glass.
- [snap] Each look on the same page, compared with the reference Customize screens.
Status: done

### S-033 Set the tint color
As the user, in Tinted I drag hue and saturation sliders, or take the color from the wallpaper.
Screens: customize
Depends: S-032
Acceptance:
- [live] The icons update live while dragging, at 60 fps or more.
Status: done

### S-034 Choose the icon size
As the user, I choose Small or Large. Large hides the labels.
Screens: customize
Depends: S-032
Acceptance:
- [snap] Both sizes match the reference.
Status: done

### S-035 Use the icon pipeline everywhere
As the user, I see the same icon on the Home Screen, dock, folders, App Library, shortcuts and search.
Screens: home, folder, app-library
Depends: S-030, S-032
Acceptance:
- [unit] One IconRepository renders source → shape → look → cache. Changing a setting refreshes every surface without a restart.
Status: done

## M5 Glass and motion (0.5)
The parts that make it feel like iOS.

### S-036 See Liquid Glass lensing
As the user, I see the dock, pill, folders and menus bend the wallpaper at their edges, with a highlight.
Screens: home, folder
Depends: S-005
Acceptance:
- [snap] An AGSL shader (or Kyant Backdrop) gives edge refraction and a specular rim, compared with the reference dock.
- [live] The highlight follows the phone's tilt. Frame time stays under 8.3 ms.
Checked 2026-11-21 on the Pixel 7: an AGSL shader paints each platter from a frosted wallpaper copy blurred once (GlassBlur), bends it in a band along the rim, and lights the rim from the gravity sensor. Dock, pill and Clear icons use a clearer glass (4 pt) so the bend shows, as in 01-home; menus and panels stay frosted. GPU frame time 6 ms median, 8 ms at p95, the same as before.
Status: done

### S-037 Set the glass strength
As the user, I slide from Clear to Tinted in Settings, like iOS 27.
Screens: settings
Depends: S-036
Acceptance:
- [snap] Both ends and the middle, light and dark.
Checked 2026-11-21 on the Pixel 7: Settings › Glass slides in twentieths; Clear lightens the blur to 0.4× and the tint to 0.3×, Tinted raises them to 2.6× and 2.5× (tint capped at 70 %). Dock shot at 0, 0.5 and 1 in light and dark; the slider in light, dark and French; a drag to Clear saved 0.0.
Status: done

### S-038 Feel iOS springs
As the user, I see app open, close, folder open and page settle move with iOS timing.
Screens: home
Depends: S-004, S-013
Acceptance:
- [manual] Timings measured from simulator recordings (simctl io recordVideo), then frame-compared with Pixel recordings (adb screenrecord).
- [live] Try drawing the app's growth out of its icon in Orchard (icon expands with a spring, then hands over to the app), since the system ignores a launcher's launch animations (S-004). Keep it only if it doesn't feel slower than the system's 155 ms open.
Checked 2026-11-21: tools/ios-motion.sh records the simulator, tools/motion-timings.py times each motion (to 90 %). iOS page settle ~265 ms, folder open ~400 ms, folder close ~253 ms; Orchard on the Pixel 7 now 242–293, 393 and 235 ms (was 305, 201, 141). The springs live in ui/Motion.kt. simctl's recordings store some frames out of order and drop frames in fast moves, so iOS times are good to about ±30 ms. The app-growth experiment was not tried: it needs the owner's feel against the system's 155 ms open (moved to Later).
Status: done

### S-039 Respect Remove animations
As the user, with "Remove animations" on, I get fades instead of zooms and no jiggle.
Screens: home
Depends: S-038
Acceptance:
- [live] The system setting is read, and the jiggle and springs turn off.
Checked 2026-11-21 on the Pixel 7 with the three animation scales at 0: edit mode stays still (two shots 170 ms apart are identical; with animations on they differ), and a folder fades in place over 200 ms instead of zooming. The setting is watched, so turning it on or off applies at once. Springs end at once, as Compose follows Android's animator scale; only the fades opt out of it (Motion.Unscaled).
Status: done

### S-040 See the wallpaper zoom
As the user, I see the wallpaper zoom slightly when an app opens and settle when I return.
Screens: home
Depends: S-038
Acceptance:
- [live] The in-app wallpaper copy scales 1.0→1.08 in sync with the launch.
Checked 2026-11-21 on the Pixel 7: tapping an icon zooms the wallpaper copy (and the glass with it) to 1.08 over the system's 155 ms open; when Orchard shows again it settles back with a spring, still moving about 450 ms after Home appears in a screen recording, most of it under the app's closing window. Off with Remove animations. An app that fails to open settles back after 700 ms.
Status: done

## M6 System (0.6)
The Android parts that make it a daily driver.

### S-041 See notification badges
As the user, I see a red count on apps with notifications, once I allow notification access.
Screens: home, settings
Depends: S-003
Acceptance:
- [live] Counts update within a second. Swipe-home has no stutter with access on (see S-009).
Checked 2026-11-21: with access on, the Pixel 10 Pro XL shows a red 1 on Blink; Amazon's notification is left out because Android has its dots off (mShowBadge=false), as are group summaries and ongoing ones. Folders add up their apps. Settings › Notification Badges opens Android's access switch (light, dark, French on the Pixel 7). Six swipes home from Settings on the Pixel 7: 3.2 % janky frames with access on, 3.4 % off, same percentiles. Counts come straight from the listener's callbacks; the 1-second update wasn't timed, because no test app could post a notification on demand.
Status: done

### S-042 See work and private apps in the App Library
As the user, I see the work profile and private space as their own App Library tiles.
Screens: app-library
Depends: S-015
Acceptance:
- [live] Private space locks and unlocks from its tile. Its apps hide when it's locked.
Checked 2026-11-21: the App Library ends with a Work tile (the Pixel 10 Pro XL's work profile) and a Private Space tile (made on the Pixel 7 with pm create-user). The private tile opens a panel whose Lock button puts the space in quiet mode: the tile becomes a padlock and its apps leave the library and search. A tap on the padlock unlocks it, through Android's screen lock when the phone has one (the Pixel 7 has none, so it opened at once). Private apps never go on the pages or in Suggestions and Recently Added. The work tile's Pause and its paused state use the same path but weren't tried, to leave the owner's work apps running.
Status: done

### S-043 Hide an app
As the user, I hide an app so it shows only in App Library search.
Screens: app-library
Depends: S-015
Acceptance:
- [unit] Hidden apps are left out of tiles and pages.
Checked 2026-11-21: unit tests (HideAppTest) show a hidden app leaves its page or folder, stays out of every tile and Suggestions, isn't put back on reload, and is forgotten when uninstalled. On the Pixel 7, Hide App at the end of Drive's App Library menu took it off the page and out of its tiles; the A to Z list leaves it out, typing "dri" finds it, and Show App there put it back in Productivity & Finance. The keyboard now closes when that menu opens from search, because it covered the last rows. layout.db upgraded from 8 to 9 with the layout kept.
Status: done

### S-044 Back up and restore my layout
As the user, I export my layout to a file and import it on a reset phone.
Screens: settings
Depends: S-011
Acceptance:
- [unit] A JSON round trip keeps pages, the dock, folders, widget kinds and appearance. Missing apps are skipped and reported.
Checked 2026-11-21: LayoutBackupTest round-trips pages, dock, folders (with names), built-in and Android widgets with their stacks, hidden and off-Home apps, the icon look and the glass, and skips and names apps the phone lacks (a two-app folder that loses one turns back into the other). On the Pixel 7, Settings › Layout › Export Layout… saved a 6.9 KB file through Android's picker; importing a copy with an extra app reported "1 app isn't on this phone: Nowhere App" and applied the file's Tinted glass; re-importing the plain export put everything back. Apps are matched by activity and profile, not user serial. Android widgets get a new host id when Android allows binding without asking; otherwise the report counts them. That path wasn't tried live, because the Pixel 7's layout has no Android widgets.
Status: done

### S-045 Use Orchard in French
As the user, I set the phone to French and every word in Orchard is French.
Screens: all
Depends: S-011
Acceptance:
- [snap] French snapshots of every screen, with no cut-off text.
Checked 2026-11-21: every string in values/ has its French, except the app name and the two language names, which stay as they are on purpose; the Kotlin code holds no on-screen literals. With Orchard set to Français on the Pixel 7: Home, an icon's menu, edit mode and its menu, the remove alert, Edit Pages, the widget gallery and Orchard's own widgets, Customize, Edit Icon, a folder, the App Library with its French category names, the Private Space tile and its Verrouiller panel, an app's menu with Masquer l'app, search with Aucun résultat, and every Settings group. No text is cut off. App names stay in the phone's language. The welcome cards weren't shot: they show only on a first launch. Settings no longer keeps the last import's report once it has been closed.
Status: done

## M7 Search and Today (0.7)
What iOS has past version one: search from any page, the Today View, and stacks that turn on their own.

### S-046 Pan the wallpaper with the pages
As the user, I choose in Settings whether the wallpaper slides a little as I change pages.
Screens: settings, home
Depends: S-011
Acceptance:
- [unit] Off keeps the wallpaper still (iOS); on moves it by WallpaperScroll's offset per page, App Library included.
- [live] The glass moves with the wallpaper, so it never shows a seam. Light, dark and French.
Status: done. Checked 2026-11-21 on the Pixel 10 Pro XL (crop 5984 × 2992): switched on, the wallpaper moves between page 1, page 2 and the App Library, and the dock glass moves with it, with no seam; switched off, pages 1 and 2 show the same wallpaper. Left off.

### S-047 Use Large Clock and Calendar widgets
As the user, I add Orchard's Clock and Calendar at the Large size.
Screens: home, widget-gallery
Depends: S-025, S-026
Acceptance:
- [unit] Clock and Calendar offer Small, Medium and Large; a Large one covers 4 × 4 cells.
- [live] Large Clock: an analog face with the day's date under it. Large Calendar: the month with today marked, and the events left today. Light, dark and French.
Checked 2026-11-21 on the Pixel 7: Large Clock (dial over the date) and Large Calendar (month with today circled in red, then the events left) in the gallery and on a page, light and dark, and in French ("Samedi 21 novembre", a week from Monday to Sunday, "Toute la journée", 24-hour times). The month and week layouts have unit tests.
Status: done

### S-048 Let a stack turn on its own (Smart Rotate)
As the user, I turn on Smart Rotate for a stack and it shows the widget I most likely want.
Screens: home
Depends: S-027
Acceptance:
- [unit] With Smart Rotate on, a stack shows the Calendar when an event starts within the hour, otherwise the widget of the app opened most recently in the last two hours, otherwise it stays. Off, it never turns. Saved with the stack.
- [live] The stack's menu has a Smart Rotate switch; the stack turns when Orchard shows again.
Checked 2026-11-21 on the Pixel 7: a stack of the Medium Clock and Chrome's bookmarks widget, with the Clock in front. Its long-press menu gained "Smart Rotate" (FR "Rotation intelligente", light and dark). Turning it on put a check beside it and the stack turned at once to Chrome's widget, since Chrome had been opened from Orchard minutes before. The calendar-within-the-hour rule, the two-hour limit, "off never turns", and the switch surviving the database (v10) and a backup are unit-tested; the calendar case wasn't tried live (no event within the hour). Note: a widget that scrolls by itself, like Chrome's bookmarks, takes vertical swipes, so its stack can't be turned by hand while it's in front; that's how Android widgets work.
Status: done

### S-049 Search from any page (Spotlight)
As the user, I swipe up on a page and search my apps, contacts and the phone's settings.
Screens: home, search
Depends: S-016, S-010
Acceptance:
- [unit] Results: apps first (App Library search rules, hidden apps included), then contacts, then settings pages, matched on any word's start, accents ignored.
- [live] A swipe up on a page opens Search with the keyboard; a swipe down anywhere still opens the notification shade (S-010). Before a query, Suggestions shows the four apps opened last. Contacts are asked for only on the first search that would show them; refused, they're left out.
- [live] Tapping a contact opens it in Contacts; a setting opens that Android Settings page. Light, dark and French.
Checked 2026-11-21 on the Pixel 7: a swipe down in the middle of a page opens Search with the keyboard, and so does a tap on the Search pill; a swipe down from the top-right quarter still opens the notification shade. Before a query, Suggestions shows the four apps opened last. Typing "ma" asked for contacts once (Allow); then "ma" showed Maps, the contact Marie Côté and a settings page, "cote" found Marie Côté, "bat" found Battery, "zzq" showed No Results. Tapping the contact opened it in Contacts (QuickContactActivity), Battery opened Settings' battery page. Light, dark and French ("Rechercher", "Annuler", "Paramètres du téléphone", "Langues"). Matching, order, suggestions and the shade's corner are unit-tested. A test contact (Marie Côté) was added to the Pixel 7.

Changed 2026-11-21 at the owner's request: Search moved to a swipe up, and a swipe down anywhere opens the notification shade again (no more top-right corner). Checked on the Pixel 7: a swipe up mid-page opened Search with the keyboard, a swipe down mid-left opened the shade. A swipe up that starts at the page dots, the dock or below is left to Android's gesture bar (home, recent apps); checked on the Pixel 7 that one from the dock doesn't open Search.
Status: done

### S-050 See the Today View
As the user, I swipe right from the first page and see a column of widgets.
Screens: today
Depends: S-021, S-047
Acceptance:
- [unit] The Today View's widgets are saved apart from the pages, in order; the first time it holds Clock (Medium) and Calendar (Medium).
- [live] Swiping right on page 1 slides the Today View in over the blurred wallpaper; Edit there adds a widget from the gallery, removes one with its "–", and moves them by dragging. Light, dark and French.
Checked 2026-11-21 on the Pixel 7: pulling right on page 1 slides the Today View in over the blurred pages, first with Clock (Medium) and Calendar (Medium). Edit shows "+", Done and each widget's "–": "–" took the Calendar out, "+" opened the gallery and added a Small Clock at the top, a long press dragged it below the Medium one, Done ended editing. A swipe left and Home both close it. After a force-stop the column came back as left (layout.db v11). Light, dark and French ("Modifier", "OK", "Samedi 21 novembre"). Default, add, remove, move, cleanup of host ids and the backup are unit-tested. Small widgets sit one per row, centered, rather than in pairs as on iOS.
Status: done

## M8 Upkeep (1.1)

### S-051 Back up the layout every week
As the user, I turn on Back Up Every Week, choose a folder once, and Orchard keeps the last few copies of my layout there.
Screens: settings
Depends: S-044
Acceptance:
- [unit] A copy is due on the first day and then 7 days after the last; only the newest 4 copies stay, in English or French names, and other files in the folder are left alone.
- [live] Turning it on opens Android's folder picker and saves a first copy at once; the footer names the folder and the last copy's day. Orchard going to the background saves a copy when one is due. Never a copy before the layout has loaded. Light, dark and French.
Checked 2026-11-21 on the Pixel 7: on, it opened the picker, saved "Orchard layout 2026-11-21.json" in Documents, and said "Saves a copy every week in “Documents” and keeps the last 4. Last copy: Nov 21, 2026." With five older copies and notes.txt in the folder, the next copy left the newest four and notes.txt. Dark and French ("Sauvegarder chaque semaine", « Documents », "21 nov. 2026"). Due days and pruning are unit-tested.
Status: done

### S-052 Ship a baseline profile
As the user, Orchard is quick from the first launch after an update, before Android learns which code to compile.
Screens: home
Depends: S-005
Acceptance:
- [build] tools/baseline-profile.sh records startup, page swipes, the Today View, the App Library and Search on a Pixel, and writes android/app/src/main/baseline-prof.txt with Orchard's real class names (the benchmark copy isn't obfuscated).
- [live] The release and daily APKs carry assets/dexopt/baseline.prof.
Checked 2026-11-21 on the Pixel 7: 6,582 rules, 597 of them in 112 Orchard classes; the daily APK carries baseline.prof. Cold start was the same within noise (about 190 to 240 ms either way), because a used phone already compiles from what it learned; the profile counts after an update, before that.
Status: done

### S-053 Choose the grid and hide app names
As the user, I pick how many apps fit on a page, and whether their names show, in Settings.
Screens: home, settings
Depends: S-011, S-021
Acceptance:
- [live] Settings › Home Screen Grid offers 4 × 6 (the default, iOS's measurements unchanged), 4 × 7, 5 × 6 and 5 × 7. Five columns shrink the icons to 86 % with 26 pt sides; seven rows share the height between the grid's top and the page dots.
- [unit] Changing the grid keeps every icon in its cell when that cell still exists, gaps included; the others take the next free cell after the icon before them, or a page of their own right after. Widgets keep their top-left when they fit. Hidden pages stay hidden. The grid is saved in layout.db (version 12) and in exported layouts.
- [live] Settings › Show App Names, on by default, takes the names off the pages' icons.
Checked 2026-11-21 on the Pixel 7: 5 × 7, 4 × 7 and 5 × 6 laid out the page with the Clock widget in place; 4 × 6 → 5 × 7 → 4 × 6 left every icon where it was; names off and on; Settings in dark English and light French. GridTest covers the moves.
Status: done

### S-054 Double-tap to lock
As the user, I double-tap the wallpaper and the phone locks, as on the Pixel Launcher.
Screens: home, settings
Depends: S-011
Acceptance:
- [live] Settings › Double-Tap to Lock shows On or Off and opens Android's Accessibility list, where "Orchard: Double-Tap to Lock" is switched on. Its service asks for no events and no window content; it only calls the global lock action, so fingerprint and face unlock still work after.
- [live] Two quick taps on the wallpaper, between the top bar and the page dots and outside edit mode, lock the phone. One tap, a double tap on the Search pill or the dock, and a double tap with the switch off do nothing.
Checked 2026-11-21 on the Pixel 7: the switch turned on through Android's own pages; a double tap on the wallpaper put the phone to sleep, a single tap and double taps on the pill and the dock didn't; the row read On after. Settings in dark English and light French. Android's details page for one service needs a system permission (it crashed Orchard), so the row opens the Accessibility list.
Status: done

### S-055 Sharper Search: answers, shortcuts, the web
As the user, Search answers sums, finds what apps can do, and hands anything else to the web.
Screens: home
Depends: S-049, S-018
Acceptance:
- [unit] Arithmetic gets an answer first: + − × ÷ ^, parentheses, "15% of 80" (« de » too), "80 + 15%", a comma as the decimal point in French. A plain number or a word gets none. Written as the language writes numbers (2 469 in French). A tap copies it.
- [live] Apps' own shortcuts (manifest and dynamic, every profile but the private space) match like apps, up to four, as "New alarm · Clock"; a tap opens one. Icons are read only for the ones shown.
- [live] Last, "Search the web for “…”" hands the query to the phone's search app (ACTION_WEB_SEARCH); Orchard itself never goes online. The search key opens the top app, else the top shortcut, else searches the web.
Checked 2026-11-21 on the Pixel 7: "15% of 80" = 12; "new" listed New alarm, New contact, New conversation and New event, and New alarm opened Clock; "zzq" showed No Results and the web row; the web row opened Android's chooser (Google or Chrome); in French "1234,5 x 2" = 2 469 and the tap put it on the clipboard. Dark English, light French. CalcTest covers the sums.
Status: done

### S-056 Dropped apps stay where they're put
As the user, an app I drop on an empty cell lands there and nothing else on the page moves.
Screens: home
Depends: S-007, S-012
Acceptance:
- [unit] Picked up from a cell, an app leaves that cell empty: a drop on an empty cell, or into a folder, moves nothing else.
- [unit] A drop on a taken cell of the same page shifts only the icons between it and the nearest gap. From another page or the dock, the icons still push on to the first gap.
- [live] Holding an icon and then dragging it down moves the icon; it doesn't open the notification shade.
Checked 2026-11-21 on the Pixel 7: Calendar dropped on an empty row and Contacts dropped into Calendar's old cell moved nothing else; Gmail dropped on Files made a folder and left its own cell empty.
Status: done

### S-057 Move several apps at once
As the user, while I hold one app in edit mode I tap others with another finger, and they all move together.
Screens: home
Depends: S-007, S-012, S-056
Acceptance:
- [unit] The apps riding along land after the one held, in the order they were tapped: on a page each takes the next cell and pushes the others on, as a drop does; in the dock only when there's room for all. Their own cells are left empty.
- [unit] Dropped on an app they make one folder with it; on a folder they all join it, in order.
- [live] A tap with a second finger on an app, while another is held, flies it under the held one with a count badge; folders, widgets and shortcuts don't join. The second finger never turns the page or opens an app.
Checked 2026-11-22 on the Pixel 7 (two fingers sent through a virtual touch screen, `uinput`): holding iOS 26 icon pack and tapping Calendar and Phone (from the dock) showed a stack with 3; dropped on an empty row, the three landed side by side and the dock closed up. Holding Phone, tapping Calendar and dropping on Social put both in the folder (dark). Light and dark; no new text.
Status: done

### S-058 Drag an app out of the App Library
As the user, I hold an app in the App Library and drag it onto a page, the dock or a folder, as on iOS.
Screens: app-library, home
Depends: S-007, S-015, S-017
Acceptance:
- [unit] An app off the pages, hidden or not, dropped on a cell, the dock or an app lands there like any other and leaves the library-only list; a full dock still refuses it.
- [unit] Add to Home Screen puts an app that isn't on the Home Screen on the first free cell, shown again if it was hidden.
- [live] A long press still opens the category menu; moving the finger then closes it, starts edit mode and slides the library away to the last page, with the app under the finger. The same works from an opened tile and from App Library search, which close as the app lifts.
- [live] The menu of an app that isn't on the Home Screen starts with Add to Home Screen.
Checked 2026-11-27 on the Pixel 7 (input motionevent): Calculator dragged from the Utilities tile, Clock from search ("clock") and Files from the opened Utilities tile each landed where dropped; Add to Home Screen put Clock on page 1's first free cell. An app already on the Home Screen moves from where it was (Files left its folder). Menu checked in light and dark, English and French ("Ajouter à l’écran d’accueil").
Status: done

## M9 Themes (1.2)
Orchard learns to wear another phone's Home Screen. iOS stays the default and looks exactly as in 1.1; One UI is the second style and proves the theme holds. Styles copy a look, never assets: no Samsung, Microsoft or Apple icons, fonts, wallpapers or brand text, and the system font or Inter stands in for theirs.

### S-059 Gather the look into one theme
As the user, nothing changes, but every screen now takes its sizes, shapes, materials, type and motion from one theme, so a second style is a new theme and not a fork of every screen.
Screens: home, folders, app-library, menus, alerts, widgets, today, search
Depends: none
Acceptance:
- [unit] `OrchardTheme` holds the metrics (today's HomeMetrics), the shapes (icon, dock, folder, widget, menu, alert), the material of each surface (Liquid Glass, frosted, flat), the label and title type, the springs, and which apps screen the style uses. The iOS theme gives exactly today's numbers (HomeMetricsTest unchanged).
- [unit] No screen reads HomeMetrics, OrchardShapes or a spring constant directly: a check in the tests fails on any use outside ui/theme.
- [snap] Home, edit mode, a folder, the App Library, a menu, an alert, Today and Search match their 1.1 screenshots in light and dark.
- [live] Cold start and page swipes are as fast as in 1.1 (tools/benchmark-android.sh, within noise).
Checked 2026-12-16 on the Pixel 7 (release build): home, a long-press menu, Search, Today and the App Library in light and dark match 1.1's screenshots pixel for pixel, except the Today clock's minutes. ThemeRulesTest finds no HomeMetrics constant, OrchardShapes, GlassPlatter, inline spring or tween outside ui/theme; all 216 unit tests pass, HomeMetricsTest unchanged. Page swipes, frosted: 4.6 ms CPU per frame at the median, 7.0 at P90, 11.2 at P99 (1.0: 5.6 / 7.0 / 15.8). Cold start 166 to 212 ms (logcat Displayed), within 1.1's 190 to 240. The theme has one material so far (Liquid Glass); the rest of HomeMetrics' iOS points (pill, badges, menus) move into MetricSpec as One UI needs them (S-061).
Status: done

### S-060 Choose a Home Screen style
As the user, I pick a style in Settings › Home Screen Style and the whole Home Screen changes, keeping my apps where they are.
Screens: settings, home
Depends: S-059, S-053
Acceptance:
- [live] Settings › Home Screen Style lists iOS (the default) and One UI, each with a small preview of its page and dock. Choosing one switches at once, without a restart; choosing iOS again brings back 1.1 exactly.
- [unit] Switching style changes only the look: every app, folder and widget keeps its cell, so switching back and forth returns the same layout. (One UI 7 dropped its 4 × 5 and 5 × 5 grids, so both styles use Orchard's grids, 4 × 6 by default.)
- [unit] The style is saved in layout.db and in exported layouts; a backup from 1.1 opens as iOS.
UX:
- Surface: a row in Settings that opens a list with previews (a choice that changes everything deserves a look first).
- States: icon pack, icon look and glass strength stay as chosen; a style that has no glass hides Glass Strength and says why in the footer.
- Words: "Home Screen Style" / « Style de l’écran d’accueil »; "iOS"; "One UI"; footer "Changes the pages, dock, folders and menus. Your apps stay where they are." / « Change les pages, le dock, les dossiers et les menus. Vos apps restent où elles sont. »
- Access: each style row reads its name and "selected"; previews are decorative to TalkBack.
Checked 2026-12-16 on the Pixel 7: Settings › Home Screen Style lists iOS and One UI with their previews; One UI switched the Home Screen at once with every app in its cell, and iOS back gave 1.1. The style is in layout.db (version 14) and exported layouts; a backup without it opens as iOS (LayoutBackupTest). Glass Strength stays, since One UI's menus and folders are still glass until S-062. English and French strings.
Status: done

### S-061 One UI pages and dock
As the user with One UI on, my pages look like a Galaxy's: its grid, icons, names, dock and page dots.
Screens: home
Depends: S-060
Acceptance:
- [unit] The One UI theme gives its own icon size, pitch and margins on Orchard's grids (4 × 6 by default, as One UI 7), One UI's rounder squircle when Customize keeps the default shape, and a dock with no platter whose apps sit in the grid's columns.
- [live] Names are white with a soft shadow, in the system font; page dots sit just above the dock. Drag, folders, widgets, badges and Search work as with iOS.
- [snap] Compared side by side with a One UI reference screen for structure and measurements only, in light and dark.
Checked 2026-12-16 on the Pixel 7, light and dark: 60-point icons in One UI's rounder squircle, white names, no dock platter, dock apps in the grid's columns, page dots just above the dock. No Galaxy at hand, so the measurements are by eye from Samsung's published screens, not side by side with a reference. OneUiThemeTest checks the grid is centered, the dock lines up in 4 and 5 columns, and six rows end above the dots on the Pixel 7 Pro. The owner tried it on the Pixel 7 the same day: works without issues.
Status: done

### S-062 One UI folders and menus
As the user with One UI on, folders and long-press menus open as on a Galaxy.
Screens: folders, menus, alerts
Depends: S-061
Acceptance:
- [live] A closed folder shows a tinted rounded square with the first apps inside; open, it is a large centered panel over a blurred page, with its name on top and a choice of folder colors.
- [live] A long press opens One UI's frosted card: shortcuts as a list, then App info, Select and Remove as a row of icons. Alerts are bottom cards with full-width buttons.
- [unit] The folder color is saved with the folder and in exported layouts; iOS ignores it.
UX:
- Words: "Folder color" / « Couleur du dossier »; "Select" / « Sélectionner »; "App info" / « Infos sur l’app »
Checked 2026-12-16 on the Pixel 7: with One UI, a long press opens a frosted card with the shortcuts listed and the app's actions (Edit Icon, App Info, Require Biometrics, Edit Home Screen, Remove App) as a row of icons; the remove alert sits at the bottom with Cancel and Remove from Home Screen side by side, light and dark; Settings hides Glass Strength and says why. Folders are frosted, open with two rows of color swatches under the panel, and take the color on their icon; the color is in layout.db (version 15) and exported layouts (LayoutBackupTest), iOS ignores it. Making a folder needs a drag adb can't give, so the folder look waits for the owner. Every surface but the dock and the dots is frosted in One UI: blurred wallpaper, no rim, a milky tint.
Status: in review

### S-063 One UI Apps screen
As the user with One UI on, a swipe up opens an Apps screen of pages A to Z with a search bar, instead of the App Library page.
Screens: app-library, home
Depends: S-061
Acceptance:
- [live] A swipe up anywhere on a page opens Apps over a blurred wallpaper; pages turn sideways, with dots. The search bar on top uses Orchard's Search (S-049, S-055). A swipe down or Home closes it.
- [unit] Apps are sorted A to Z by name in the phone's language (French accents sorted as letters), or in my own order once I drag one; hidden apps stay hidden; work and private apps have their own tabs, as in S-042.
- [live] Dragging an app out of Apps puts it on a page, as S-058 does from the App Library.
UX:
- Words: "Apps" / « Applications »; "Search" / « Rechercher »; "Sort: A to Z / Custom" / « Trier : de A à Z / Personnalisé »
Checked 2026-12-16 on the Pixel 7: with One UI, a swipe up opens Apps over the frosted wallpaper, A to Z in pages of the grid's columns by six rows with dots, and tabs for Personal and Private Space (locked: an Unlock button), light and dark. The bar opens Orchard's Search, closing Apps under it; a swipe down, Back or Home closes Apps. Holding Camera and moving on carried it to the page under. One UI has no App Library page. AppsListTest covers French sorting, tabs, hidden apps and pages. Not built: a custom order (Sort: A to Z / Custom), moved to Later.
Status: in review

### S-064 One UI motion
As the user with One UI on, things move as on a Galaxy: quicker, smoother, with little bounce.
Screens: home, folders, app-library
Depends: S-061
Acceptance:
- [unit] The One UI theme's springs are stiffer and damped further than iOS's; Remove animations (S-039) still turns both off.
- [live] Opening a folder or Apps, turning pages and dropping an icon feel smooth on the Pixel 7, with no dropped frames in tools/benchmark-android.sh.
Checked 2026-12-16: ThemeMotion.OneUi has every spring at least as stiff and as damped as iOS's (0.75 or more) and every timed curve no longer (OneUiThemeTest); Remove animations still swaps zooms for the fade in either style. tools/benchmark-android.sh gained swipePagesOneUi (the benchmark copy starts in a style from its launch): frame CPU P50 3.8, P90 5.9, P99 9.5 ms, overrun P99 −0.2 ms, so no dropped frames; iOS frosted P50 4.9, P90 7.2, P99 11.4; tinted P50 4.0, P90 5.9, P99 20.1. How it feels waits for the owner.
Status: in review

### S-065 Pixel style
As the user, I choose Pixel in Settings › Home Screen Style and my Home Screen looks like a Pixel's.
Screens: home, folders, app-library, settings
Depends: S-064
Acceptance:
- [live] Round icons, the date over the first page, no dock platter, a search bar under the dock that opens Search, page dots only while the pages move; measured against the Pixel Launcher on the owner's Pixel 7 Pro.
- [live] Menus, folders, sheets and alerts are Material You panels in the wallpaper's colors (Android 12 and later), light and dark; menus are a list with icons first; alerts are dialogs with their buttons side by side.
- [live] A swipe up opens an app drawer that scrolls, with tabs for the work profile and private space; a swipe down from its top closes it.
- [unit] Six rows fit above the dots on a 412 × 892 dp screen; with Settings › Home Screen Grid's new 4 × 5, rows sit 112 dp apart, as the Pixel's.
UX:
- Words: "Pixel" / « Pixel »; "4 × 5" / « 4 × 5 »
- No Google logo, font or icon: the bar shows a magnifier and "Search".
Checked 2026-12-16 on the Pixel 7 Pro, side by side with its own Pixel Launcher (opened directly, the Home role untouched): home, menu, drawer, dark. Real icons are 61 dp and names 14 sp; Orchard's are 58 and 13 so six rows fit. PixelNothingThemeTest and GridTest pass.
Status: in review

### S-066 Nothing style
As the user, I choose Nothing in Settings › Home Screen Style and my Home Screen looks like Nothing OS.
Screens: home, folders, app-library, settings
Depends: S-064
Acceptance:
- [live] Round icons drawn in black and white everywhere (pages, dock, folders, Apps, Search, menus), the current page's dot in red, no dock platter.
- [live] Menus, folders, sheets and alerts are plain solid panels, near black in dark and near white in light; alerts are dialogs; the app drawer scrolls.
- [unit] The theme's materials, filter and accent; six rows fit above the dots.
UX:
- Words: "Nothing" / « Nothing »
- None of Nothing's fonts, icons or wallpapers.
Checked 2026-12-16 on the Pixel 7 Pro: home, drawer, menu and remove alert, light and dark.
Status: in review

## Later
- One UI Apps screen: a custom order (Sort: A to Z / Custom), dragging apps within Apps in its own edit mode (from S-063).
- Draw an app's growth out of its icon before the system's open (from S-038), kept only if it doesn't feel slower than the system's 155 ms.
- XL (4 × 6) sizes and more built-in widgets (weather, photos), after S-047.
- Swipe home into the icon, again: a control test with Lawnchair on Android 17, and the icon surface and finish callback in the reply (S-009 finding).
- More styles on the theme from M9, one story each when chosen: classic iOS 6 (glossy icons, linen, a shiny dock). Pixel and Nothing are S-065 and S-066.
- Windows Phone: its own launcher rather than an Orchard style. Live tiles in a vertical scroll, no dock or pages, and an A to Z list to the right are a different Home Screen; it could reuse Orchard's data layer (apps, icons, widgets, backups) once that is a library.

## Dropped
- Fake lock screen: reviewers say it fights the real one.
- Fake Control Center: same reason. Android keeps its quick settings.
- Fake Recents: needs root and breaks on Android 16 and later.
- Ads, analytics, accounts: personal app.
