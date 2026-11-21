#!/bin/zsh
# Captures the iOS 27 Home Screen reference (docs/screens) from the simulator by driving SpringBoard
# with an XCUITest. Usage: tools/ios-reference.sh [light|dark]. PNGs and element dumps stay local.
set -euo pipefail
ROOT="${0:A:h:h}"
cd "$ROOT/tools/ios-reference"
UDID=${UDID:-$(xcrun simctl list devices available | awk -F'[()]' '/iPhone 18 Pro Max/ {print $2; exit}')}
LOOK=${1:-light}
OUT="$ROOT/docs/screens/${LOOK}"
mkdir -p "$OUT"
xcrun simctl boot "$UDID" 2>/dev/null || true
xcrun simctl bootstatus "$UDID" -b >/dev/null
xcrun simctl ui "$UDID" appearance "$LOOK"
xcodegen -q
TEST_RUNNER_SHOTS_DIR="$OUT" xcodebuild test -quiet -project OrchardReference.xcodeproj -scheme Shots \
  -destination "id=$UDID" -derivedDataPath "$HOME/Library/Developer/Orchard/ios-reference" 2>&1 | grep -E "error|Test Case|passed|failed" || true
ls "$OUT"
