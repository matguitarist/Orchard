#!/bin/zsh
# Builds and installs an Orchard copy on the Pixel, and keeps the Home role if that copy held it.
# Reinstalling a Home app drops its role and Android shows its "choose a Home app" picker.
# Usage: tools/install-android.sh [release|test|debug]   (release is the default: io.github.matguitarist.orchard)
# release is the owner's Home app, signed with the release key (android/keystore.properties).
# test is the "daily" build: optimized like a release (R8, not debuggable), debug-signed, for checks.
set -euo pipefail
ROOT="${0:A:h:h}"
COPY=${1:-release}
export JAVA_HOME=/opt/homebrew/opt/openjdk@21 PATH=/opt/homebrew/opt/openjdk@21/bin:$PATH
# The phone given in ANDROID_SERIAL, else the first Pixel adb lists.
export ANDROID_SERIAL=${ANDROID_SERIAL:-$(adb devices -l | awk '/model:Pixel/ {print $1; exit}')}
[[ -n "$ANDROID_SERIAL" ]] || { echo "Connect the Pixel and unlock it."; exit 1; }
case $COPY in
  release) PKG=io.github.matguitarist.orchard TASK=assembleRelease APK=release/app-release.apk
           [[ -f "$ROOT/android/keystore.properties" ]] || { echo "android/keystore.properties is missing: no release key"; exit 1; } ;;
  test)    PKG=io.github.matguitarist.orchard.test TASK=assembleDaily APK=daily/app-daily.apk ;;
  debug)   PKG=io.github.matguitarist.orchard.debug TASK=assembleDebug APK=debug/app-debug.apk ;;
  *)       echo "usage: tools/install-android.sh [release|test|debug]"; exit 1 ;;
esac
# Stop on a failed build: installing the APK left from the last build would test old code.
BUILD=$(cd "$ROOT/android" && ./gradlew -q :app:$TASK 2>&1) || { print -r -- "$BUILD" | grep -v "SDK XML"; echo "build failed: nothing installed"; exit 1; }
print -r -- "$BUILD" | grep -v "SDK XML" || true
WAS_HOME=$(adb shell cmd role get-role-holders --user 0 android.app.role.HOME | tr -d '\r')
adb install -r "$ROOT/android/app/build/outputs/apk/$APK" >/dev/null
# Compile it now with the baseline profile, as the Play Store would, instead of running slow until the phone is idle.
# adb install leaves the profile inside the APK; profileinstaller's receiver hands it to ART first, or the compile
# finds no profile and stops at "verify" (interpreted code).
adb shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE "$PKG/androidx.profileinstaller.ProfileInstallReceiver" >/dev/null
adb shell cmd package compile -m speed-profile -f "$PKG" >/dev/null
if [[ "$WAS_HOME" == "$PKG" ]]; then
  adb shell cmd role add-role-holder --user 0 android.app.role.HOME "$PKG" 0
  adb shell input keyevent KEYCODE_HOME
fi
[[ $COPY == release ]] && { mkdir -p "$ROOT/dist"; cp "$ROOT/android/app/build/outputs/apk/$APK" "$ROOT/dist/Orchard-release.apk"; }
echo "installed $PKG (Home role: $(adb shell cmd role get-role-holders --user 0 android.app.role.HOME | tr -d '\r'))"
