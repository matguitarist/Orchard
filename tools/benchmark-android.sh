#!/bin/zsh
# Runs Orchard's macrobenchmarks (android/macrobenchmark) on the Pixel against a release build.
# The benchmark copy is its own app (io.github.matguitarist.orchard.benchmark): the Home app is untouched.
# Results: android/macrobenchmark/build/outputs/connected_android_test_additional_output/
set -euo pipefail
ROOT="${0:A:h:h}"
export JAVA_HOME=/opt/homebrew/opt/openjdk@21 PATH=/opt/homebrew/opt/openjdk@21/bin:$PATH
export ANDROID_SERIAL=${ANDROID_SERIAL:-$(adb devices -l | awk '/model:Pixel/ {print $1; exit}')}
[[ -n "$ANDROID_SERIAL" ]] || { echo "Connect the Pixel and unlock it."; exit 1; }
HOME_APP=$(adb shell cmd role get-role-holders --user 0 android.app.role.HOME | tr -d '\r')
# The benchmark copy has a HOME filter too: while it's installed, Android forgets the preferred Home
# activity. Gradle uninstalls it after the run; then the role is set again so Home works without the picker.
restore_home() {
  [[ -n "$HOME_APP" ]] || return
  adb shell cmd role remove-role-holder --user 0 android.app.role.HOME "$HOME_APP" 0
  adb shell cmd role add-role-holder --user 0 android.app.role.HOME "$HOME_APP" 0
}
trap restore_home EXIT
cd "$ROOT/android" && ./gradlew :macrobenchmark:connectedBenchmarkAndroidTest "$@"
