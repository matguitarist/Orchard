#!/bin/zsh
# Builds and installs an Orchard copy on the Pixel, and keeps the Home role if that copy held it.
# Reinstalling a Home app drops its role and Android shows its "choose a Home app" picker.
# Usage: tools/install-android.sh [test|debug]   (test is the default: io.github.matguitarist.orchard.test)
# test is the "daily" build, the owner's Home app: optimized like a release (R8, not debuggable), debug-signed.
set -euo pipefail
ROOT="${0:A:h:h}"
COPY=${1:-test}
export JAVA_HOME=/opt/homebrew/opt/openjdk@21 PATH=/opt/homebrew/opt/openjdk@21/bin:$PATH
# The phone given in ANDROID_SERIAL, else the first Pixel adb lists.
export ANDROID_SERIAL=${ANDROID_SERIAL:-$(adb devices -l | awk '/model:Pixel/ {print $1; exit}')}
[[ -n "$ANDROID_SERIAL" ]] || { echo "Connect the Pixel and unlock it."; exit 1; }
PKG=io.github.matguitarist.orchard.$COPY
if [[ $COPY == test ]]; then TASK=assembleDaily APK=daily/app-daily.apk; else TASK=assembleDebug APK=debug/app-debug.apk; fi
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
echo "installed $PKG (Home role: $(adb shell cmd role get-role-holders --user 0 android.app.role.HOME | tr -d '\r'))"
