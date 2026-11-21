# Fix log

One entry per bug fixed: what happened, why, and the rule it teaches.

## 2026-11-21: The daily build ran as interpreted code after every install
`tools/install-android.sh` compiled the `.test` copy with `speed-profile` right after `adb install`, but adb leaves
the baseline profile inside the APK (`assets/dexopt/baseline.prof`): ART found no profile and stopped at
`verify`, so Orchard ran interpreted until the phone's idle job compiled it, unlike a Play Store install. Fixed
by sending profileinstaller's `INSTALL_PROFILE` broadcast before compiling; `dumpsys package dexopt` now shows
`status=speed-profile` on both Pixels.
Rule: after a sideload, check the compile status, not only that the compile command said Success.

## 2026-11-21: The Today View stopped half way in, over a still dimmed page
Pulling past the first page and letting go sometimes left the Today View (S-050) half open, its dim frozen. On
release the pager's overscroll started the view's settle spring, then the pager's own snap ran and passed its
(zero) moves to the same `drag` the finger uses, which cancelled the spring. Fixed by letting only the
finger's moves (`NestedScrollSource.UserInput`) drive the view, and ignoring a zero move.
Rule: an animation started on release must not be cancelled by moves that aren't the finger's.

## 2026-11-21: A tap in Search opened the app under it
Search (S-049) and App Library search (S-016) drew a dimmed backdrop with no touch handling, so a tap on an
empty spot (or just beside Cancel) went through to the icon underneath and opened it. Fixed with
`searchScrim`, which takes every touch on the backdrop; in Search a tap on an empty spot now closes it, and
Cancel is gone.
Rule: an overlay that covers something tappable must take the touches itself, not only draw over it.

## 2026-11-21: The remove alert named Orchard's own widgets ""
Removing a Clock or Calendar widget (S-025, S-026), or a stack showing one, asked "Remove “” Widget?". The alert
looked the name up among the installed apps by the widget's provider, and Orchard's own widgets have none.
Fixed by naming it with `widgetLabel`, the function the label under the widget already used.
Rule: one function names a thing for every surface; a second lookup drifts the day a new kind of thing comes.
