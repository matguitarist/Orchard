# Orchard

An iOS 27-style Home Screen (launcher) for the owner's Pixel 10 Pro XL. Kotlin, Jetpack Compose, Android 13+ (min SDK 33), in `android/`.

@~/.claude/project-layout.md

## Where things are
- `docs/BRIEF.md`: what Orchard is. `docs/STORIES.md`: the backlog and the source of the "Orchard Roadmap" project in Thimble.
- `docs/research/launcher.md`: platform limits and decisions. `docs/screens/INDEX.md`: the iOS 27 reference. The PNGs are local only.
- `docs/GLOSSARY.md`: one name per thing, in English and French.
- Code: `android/app/src/main/kotlin/io/github/matguitarist/orchard/`
  - `data/`: apps, layout, prefs
  - `system/`: Home role, wallpaper
  - `ui/`: screens

## Build and check (android-verify)
```zsh
export JAVA_HOME=/opt/homebrew/opt/openjdk@21 PATH=/opt/homebrew/opt/openjdk@21/bin:$PATH
cd android && ./gradlew -q :app:assembleDebug -PtestCopy && ./gradlew -q :app:testDebugUnitTest
```
- Packages: `io.github.matguitarist.orchard` (release: the owner's Home app since 2026-12-01; never clear it), `.test`, `.debug`. The release is signed with the release key in `~/Library/Developer/Orchard/orchard-release.jks`, which `android/keystore.properties` (git-ignored) points to; losing either means a new key and a reinstall, so back both up. `-PtestCopy` builds a debuggable `.test` for checks; `tools/install-android.sh test` installs the `daily` build type instead: `.test` optimized like a release (R8, not debuggable, debug-signed). `run-as` works on neither the release nor `daily`; Export Layout does.
- Baseline profile: `tools/baseline-profile.sh` (with `ANDROID_SERIAL` set to the Pixel 7) records it again into `android/app/src/main/baseline-prof.txt`; rerun after big UI changes.
- Install on the Pixel with `tools/install-android.sh [release|test|debug]` (release by default; its APK is also copied to `dist/`). It keeps the Home role: a plain `adb install -r` drops it and makes Android show its "choose a Home app" picker on the owner's phone. Even with the role kept, Android sometimes shows that picker anyway; the script then picks its copy by name and taps Always, so each copy needs its own name (an old `.test` called just "Orchard" makes it stop and ask).
- iOS reference: `tools/ios-reference.sh [light|dark]` drives the simulator's SpringBoard (XCUITest), and `swift tools/side-by-side.swift a.png b.png out.png` compares two shots.
- Pin adb to the Pixel: `export ANDROID_SERIAL=$(adb devices -l | awk '/model:Pixel/ {print $1; exit}')`.

## Rules
- Reference iOS from the simulator (iOS 27, iPhone 18 Pro Max) for structure and measurements only. Ship no Apple icons, wallpapers or text.
- No ads, no analytics, no network.
- Every string in `values/` and `values-fr/` (vous, French spacing).
- Done: it builds, the unit tests pass, and the screen is checked on the Pixel in light and dark, and in French when text changed.
