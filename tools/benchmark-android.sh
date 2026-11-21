#!/bin/zsh
# Runs Orchard's macrobenchmarks (android/macrobenchmark) on the Pixel against a release build.
# The benchmark copy is its own app (io.github.matguitarist.orchard.benchmark): the Home app is untouched.
# Results: android/macrobenchmark/build/outputs/connected_android_test_additional_output/
set -euo pipefail
ROOT="${0:A:h:h}"
export JAVA_HOME=/opt/homebrew/opt/openjdk@21 PATH=/opt/homebrew/opt/openjdk@21/bin:$PATH
export ANDROID_SERIAL=$(adb devices -l | awk '/model:Pixel/ {print $1; exit}')
[[ -n "$ANDROID_SERIAL" ]] || { echo "Connect the Pixel and unlock it."; exit 1; }
cd "$ROOT/android" && ./gradlew :macrobenchmark:connectedBenchmarkAndroidTest "$@"
