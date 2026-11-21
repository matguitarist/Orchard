# iOS-style launcher on Android

Research for Orchard. Done 2026-11-20.
[V] verified in a source, [K] from knowledge, [U] unverified, test first.

Question: what makes the best iOS 27-style home screen on a Pixel, and what can Android 17 do without root?
Decisions it informs: version one features, the glass approach, the icon pipeline.

## Findings

### Market
- Every iOS clone on Play has ads and none is open source. [V] Play listings, scraped 2026-11-20.
  - Glass Launcher (LuuTinh, 10M+, 4.7)
  - Liquid Glass Launcher (com.awsmaps.liquidglass, 4.8)
  - Grice Launcher – Liquid Glass UI
  - OS 27 Launcher (com.tunm.oslauncher)
- The newest clones all copy the iOS 26 icon looks (Default/Colourful, Dark, Clear, Tinted), offer 4–9 shapes and an App Library. [V] same listings
- Nova (ads since the Instabridge purchase, development stopped in Sept 2025) and Niagara (tint, no blur) have no real glass. Lawnchair is open source but only ships nightlies since April 2026. [V] androidauthority.com/nova-launcher-acquisition-ads-update-3633871, 9to5google.com/2025/09/08/nova-launcher-shutting-down, github.com/LawnchairLauncher/lawnchair/releases
- Liquid Glass Launcher does lens refraction and a tilt highlight on Android 13+ and falls back to flat on 10–12. [V] its listing

### Platform (Android 17, Pixel 10 Pro XL, no root)
- Home: an activity with the HOME category, plus `RoleManager.createRequestRoleIntent(ROLE_HOME)`. [V] developer.android.com/reference/androidx/core/role/RoleManagerCompat
- Apps: `LauncherApps` covers each profile's activities, shortcuts (default launcher only), package changes, the work profile, and private space (needs `ACCESS_HIDDEN_PROFILES`, a normal permission). [V] developer.android.com/reference/android/content/pm/LauncherApps, source.android.com/docs/security/features/private-space
- Recents always stays in the Pixel Launcher. Swipe-home into the icon uses `GestureNavContract` (Niagara and Lawnchair rely on it). QuickSwitch needs root and is likely broken on 16+. [V] docs.lawnchair.app/troubleshooting/gesture-navigation-issues, xda-developers.com/third-party-launchers-animation-pixel-phones. Android 17 behavior [U].
- Widgets: `AppWidgetHost` → `bindAppWidgetIdIfAllowed` → `ACTION_APPWIDGET_BIND` → the widget's configure activity. The picker and resizing are ours to build. [V] developer.android.com/reference/android/appwidget/AppWidgetManager
- Wallpaper pixels: `getDrawable` throws from Android 14 on, except for apps with MANAGE_EXTERNAL_STORAGE ("All files access"). [V] developer.android.com/reference/android/app/WallpaperManager
- `RenderEffect` blur works on our own content only, so the glass needs our own drawn copy of the wallpaper. A layer blur also leaves pixels outside its clip sharp, so a lens that samples past the rim reads unblurred wallpaper there: Orchard blurs the copy once instead (S-036, checked on the Pixel 7). Window blur (`setBackgroundBlurRadius`) is device-dependent and off in battery saver. [V] developer.android.com/reference/android/graphics/RenderEffect, source.android.com/docs/core/display/window-blurs
- Libraries: Haze blurs on Android 12+. Kyant's Backdrop does Liquid Glass with AGSL refraction and highlights on Android 13+ (Apache-2.0). [V] chrisbanes.github.io/haze, github.com/Kyant0/AndroidLiquidGlass
- Tinted icons: `AdaptiveIconDrawable.getMonochrome()` on Android 13+. Without that layer, generate one (Lawnchair uses AOSP MonochromeIconFactory). [V] developer.android.com/reference/android/graphics/drawable/AdaptiveIconDrawable
- Icon packs: `appfilter.xml` in res/xml, res/raw or assets, with iconback, iconmask, iconupon and scale for apps the pack doesn't cover. [V] github.com/LawnchairLauncher/lawnchair/wiki/Icon-pack-support. Discovery through `org.adw.launcher.THEMES` and `com.novalauncher.THEME` [K].
- App-open animation: on Android 17 (Pixel 10 Pro XL, 2026-11-21), Orchard's launch options are ignored. `makeScaleUpAnimation`, `makeClipRevealAnimation` and `makeCustomAnimation` all play the same thing, through `LauncherApps.startMainActivity` and through `Activity.startActivity`: the shell's `DefaultTransitionHandler` open animation, a window scaling in from the screen's center with a fade, in about 155 ms. Only a launcher with a remote transition (the Pixel Launcher's Quickstep) grows the app out of its icon. [V] screen recordings and `WindowManagerShell` logs (S-004)
- Badges need a `NotificationListenerService` that the person enables. [K] One report says Notification Access makes swipe-home stutter on Nova, Lawnchair and Niagara. [U] nothing.community/d/51399
- Swipe down for notifications: `EXPAND_STATUS_BAR` (normal permission) plus a hidden `expandNotificationsPanel` reached by reflection. [V]/[K]; Android 17 [U]

### Design (iOS 27)
- Grid of 4×6 plus a 4-slot dock. Icons snap to the grid but can leave gaps (iOS 18+). [V] macrumors.com/how-to/ios-18-arrange-icons-around-your-iphone-wallpaper
- Measured on the iPhone 18 Pro Max simulator, 1320×2868 px at 3x (docs/screens/01-home.png), so ±3 pt:
  - icon about 67 pt, column pitch about 100 pt, row pitch about 109 pt
  - small widget about 176 pt square
  - dock platter about 405×116 pt, inset about 18 pt from the sides, continuous corners
  - search pill centered about 160 pt above the bottom
  - labels about 12 pt, white with a soft shadow

  Exact numbers are [U] until story S-002.
- Customize: Default, Dark, Clear and Tinted, each Light/Dark/Auto, with Small/Large size (Large hides labels). Tinted has hue and saturation sliders. In Clear, widgets go clear too. [V] macrumors.com/guide/ios-26-home-screen, techcrunch.com/2025/09/24/…
- Long-press on the wallpaper: Add Widget, Customize, Edit Wallpaper, Edit Pages. [V] 9to5mac.com/2026/04/19/ios-27-new-customization-feature-on-home-screen. Edit mode: jiggle, "–" badges, Edit/Done at the top. [K]
- Widgets: small 2×2, medium 4×2, large 4×4, and new in iOS 27 extra-large 4×6. [V] 9to5mac.com/2026/10/14/ios-27-adds-brand-new-widgets-for-your-iphones-home-screen. Stacks swipe vertically. [K]
- Liquid Glass is mainly lensing, not blur:
  - an edge highlight that follows tilt, and a shadow that adapts to what's behind
  - appears and disappears by ramping the lens, not by fading
  - a gel-like stretch on touch

  [V] developer.apple.com/videos/play/wwdc2025/219. iOS 27 adds a strength slider from ultraclear to fully tinted, plus clearer glass with brighter highlights. [V] tomsguide.com (headline only), liquidglassdesign.com (blog)
- App Library: Suggestions and Recently Added first, then automatic categories. Each tile shows 3 big icons plus 4 small ones. Search opens an A–Z list. [K]

## Likes and dislikes
| App | People like | People dislike | Sources |
| --- | --- | --- | --- |
| Glass Launcher (LuuTinh) | Closest iPhone look; smooth; App Library and glass | Ads, with no way to pay them off; App Library categories fixed; glass gone with live wallpaper; stale weather widget | play.google.com/store/apps/details?id=com.luutinhit.launcherios |
| Phone 16 / OS Launcher clones | Look like an iPhone | Lag; ads block setup; layout wiped after a reset; broken calendar widget; App Library not A–Z; white border around icons; extra permissions; fake lock screen fights the real one | Play listings of com.launcheriphone.ioslauncher and similar |
| Liquid Glass – iOS 26 Launcher | Glass looks real | Laggy; glass icons render badly; rated 2.9 | appbrain.com/app/…/com.theminimalist.liquidglass |
| Liquid Glass Launcher (awsmaps) | Refraction, 4 looks, third-party packs, 22 widgets | Banner ads in settings; Pro paywall | Play listing |
| Lawnchair | Open source, no ads, Pixel-like, icon packs | Beta quality; packs that don't apply; themed-icon breakage; recents needs root | github.com/LawnchairLauncher/lawnchair/issues/7459, /7254 |
| Nova | 5 shapes; reshapes legacy icons on a plate; animates the app back into its icon | Abandoned; now has ads | 9to5google.com, xda-developers.com |
| Niagara | No ads, polished | No glass; Quick Switch not supported | help.niagaralauncher.app/article/7-gesture-navigation |

Patterns:
- What people want everywhere: an iPhone look that is smooth, plus icon packs and shapes.
- What people dislike everywhere, which is our chance to do better:
  - ads and tracking
  - lag in the glass
  - fake system screens (lock screen, Control Center)
  - broken calendar and weather widgets
  - icon packs and tints applied inconsistently
  - App Library categories that can't be changed

## Feature matrix
| Feature | LuuTinh | awsmaps | Lawnchair | Nova | Version one? |
| --- | --- | --- | --- | --- | --- |
| Pages + dock, edit mode | yes | yes | yes | yes | M1 |
| Glass dock / folders | frost | lens | dock tint | no | M1 frost, M5 lens |
| Folders | yes | yes | yes | yes | M2 |
| App Library | yes | yes | no | no | M2 |
| Android widgets | some | yes | yes | yes | M3 |
| Own widgets (clock, calendar) | yes | 22 | no | no | M3 (clock, calendar) |
| Shapes | – | 9 | yes | 5 | M4 (4) |
| Third-party icon packs | – | yes | yes | yes | M4 |
| Looks: Dark/Clear/Tinted | yes | Pro | themed | no | M4 |
| Swipe-home into the icon | ? | ? | yes | yes | M5 |
| Badges | yes | yes | yes | yes | M6 |
| Spotlight search | yes | yes | yes | yes | Later |
| Fake lock screen / Control Center | yes | yes | no | no | Dropped |

## Decisions
1. No ads, no analytics, no network except what a widget asks for, because ads are the top complaint everywhere. [V]
2. Glass: ask for "All files access" once, read the wallpaper, draw it in-app in sync with page scroll, frost it with Haze in M1, and lens it with an AGSL shader (or Kyant Backdrop) in M5. Without the permission, fall back to a tinted platter. [V] WallpaperManager. Planned test: S-001's probe draws the wallpaper on the Pixel.
3. Min SDK 33 (Android 13), so RenderEffect, AGSL and monochrome icons are always there. Target 37. [V]
4. One icon pipeline: source (pack › adaptive › legacy on a plate) → shape mask → look → cache. It runs in one place, so packs, shapes and tints can't disagree. [V] Lawnchair issues
5. Swipe-home through `GestureNavContract`, tested early on Android 17 with Notification Access on and off. No fake Recents. [V]/[U] Planned test: S-009.
6. App Library categories come from `ApplicationInfo.category` plus a built-in package map, and can be changed by the person (a complaint about LuuTinh). [V]
7. No fake lock screen or Control Center, which reviewers say fight the real ones. [V]

## Open questions
- [U] Exact iOS 27 metrics and timings: measure from simulator screenshots and screen recordings (S-002, S-041).
- [U] GestureNavContract on Android 17 / Pixel 10 Pro XL (S-009).
- [U] Does `expandNotificationsPanel` reflection still work on Android 17? (S-008)
- [U] Glass frame cost: does a full-screen blur stay at 120 Hz on a Tensor G5? (S-005 checks the frame times)

## Swipe home into the icon (S-009), 2026-11-21

Tested on the Pixel 10 Pro XL, Android 17, gesture navigation, with the Pixel Launcher's QuickStep as the recents provider.

- Android 17 still sends `gesture_nav_contract_v1` to a third-party Home app when the user swipes up from an app: the component, the user, and a reply `Message`. Orchard reads it in `onNewIntent` (`system/GestureNavContract.kt`).
- Orchard answers 6 ms after QuickStep starts the Home intent, with the icon's bounds in screen pixels (Launcher3's keys; no surface, no finish callback).
- The window still shrinks toward the centre and fades, QuickStep's default. It seems to fix its target rectangle in the same frame it starts the Home intent, so a reply from another process can't arrive in time. Recorded frame by frame with `screenrecord` (fast flings; a slow hold opens Recents and sends no contract).
- Orchard keeps answering: it costs nothing, and it works if a future QuickStep waits for the reply. A control test with another launcher that implements the contract (Lawnchair) would show whether any third-party launcher gets the icon animation on Android 17.
- Related: from an app, Home now comes back to the page that was showing, as on iOS. Only a Home press while Orchard is already in front goes to the first page. Android pauses the activity before `onNewIntent` even then, so "in front" means "not stopped since the last resume".

## Desktop mode on an external display: dropped, 2026-11-21

Tried in 284fe3f (reverted): a `DesktopActivity` with the `SECONDARY_HOME` category, a dock of the phone's dock apps and an All Apps grid, opening apps on that display with `ActivityOptions.setLaunchDisplayId`.

- It works as far as Android lets it: because Orchard holds the Home role, Android 17 starts Orchard's secondary home on a monitor instead of the Pixel Launcher's (simulated display on the Pixel 7, a real dock on the Pixel 10 Pro XL).
- But Android draws its own taskbar on the monitor (the Pixel Launcher's: app drawer, pinned apps, Back/Home/Recents), and the window frames, window switching and running apps belong to SystemUI and the recents provider. A third-party Home app can't replace or read them, so Orchard could only add a second dock above Android's taskbar.
- Decision: no desktop mode. Owning the monitor needs the system's recents provider, so a custom ROM, not a Home app.
