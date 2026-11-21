#!/bin/zsh
# Generates Orchard's baseline profile on a Pixel (BaselineProfileGenerator) and copies it to
# android/app/src/main/baseline-prof.txt. The benchmark copy is its own app; the Home app is untouched.
# Pick the phone with ANDROID_SERIAL; Android 13 or later, no root needed.
set -euo pipefail
ROOT="${0:A:h:h}"
"$ROOT/tools/benchmark-android.sh" -Pandroid.testInstrumentationRunnerArguments.class=io.github.matguitarist.orchard.macrobenchmark.BaselineProfileGenerator
OUT="$ROOT/android/macrobenchmark/build/outputs/connected_android_test_additional_output"
# With includeInStartupProfile the rule writes its rules as "-startup-prof.txt"; same format either way.
PROFILE=$(find "$OUT" \( -name '*BaselineProfileGenerator_generate-baseline-prof.txt' -o -name '*BaselineProfileGenerator_generate-startup-prof.txt' \) | head -1)
[[ -n "$PROFILE" ]] || { echo "No profile came out of the run."; exit 1; }
cp "$PROFILE" "$ROOT/android/app/src/main/baseline-prof.txt"
echo "baseline-prof.txt: $(wc -l < "$ROOT/android/app/src/main/baseline-prof.txt") rules"
