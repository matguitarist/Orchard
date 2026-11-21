# Orchard
A home screen for my Pixel that looks and moves like the iOS 27 home screen: glass dock, folders, App Library, widgets, with icon packs and four icon shapes. For personal use, sideloaded.

## Replaces
The Pixel Launcher on my Pixel 10 Pro XL (Android 17). It also replaces the ad-filled iOS clones on Play (research: docs/research/launcher.md).

## Main jobs
1. Open an app from a home page or the dock.
2. Arrange the home screen: move apps, make folders, add widgets, hide apps in the App Library.
3. Change the look: icon shape, icon pack, icon look (Default, Dark, Clear, Tinted), and glass strength.

## Data
- Page: id, order, hidden
- Item: id, page or dock or folder, cell (x, y), span (w, h), kind (app, folder, widget)
- App: component, user (profile), label, category, hidden, custom icon
- Folder: title, apps in order
- Widget: appWidgetId or a built-in kind, size (S 2×2, M 4×2, L 4×4, XL 4×6)
- Appearance: shape, icon pack, look, light/dark/auto, tint hue and saturation, icon size, glass strength

## Platforms
Android only. Kotlin, Jetpack Compose, Gradle in `android/`. Min SDK 33, target 37.

## Shape
Full-screen home activity: horizontal home pages, then the App Library as the last page. Settings is its own screen, opened from the wallpaper long-press menu.
- Local data in SQLite, works offline, no accounts.
- No network, except what a widget asks for.
- No ads, no analytics.

## System hooks
- HOME role
- `LauncherApps`: apps, shortcuts, the work profile, private space
- `AppWidgetHost`
- `WallpaperManager`, with "All files access" to read the wallpaper for the glass
- `GestureNavContract` for swipe-home
- a `NotificationListenerService` for badges
- `EXPAND_STATUS_BAR` for swipe-down

## Reference
The iOS 27 home screen in the Xcode simulator (docs/screens/INDEX.md). Feature reference: Liquid Glass Launcher (com.awsmaps.liquidglass) and Nova's icon handling.

## Look
As close to iOS 27 as the platform allows:
- a 4×6 grid of continuous-corner squircle icons
- labels in Inter, or the system font, standing in for SF Pro
- Liquid Glass with lensing and edge highlights
- iOS springs

Settings looks like iOS Settings: grouped inset lists. English and French, following the system language with a choice in Settings.
No Apple icons, wallpapers or brand text are shipped.

## Not in version one
- Spotlight search (swipe down opens notifications instead)
- A fake lock screen, Control Center or Recents. Android keeps those.
- Today View and Smart Rotate for widget stacks

Accepted gaps:
- Recents and the app switcher stay Pixel's, since they need root.
- Without "All files access", the glass falls back to a tinted platter.
