#!/bin/zsh
# Records the iOS 27 simulator while ReferenceShots.test20Motion swipes pages, opens a folder and an app (S-038).
# Usage: tools/ios-motion.sh out.mov. The video stays local; only the timings measured from it go in docs.
set -euo pipefail
ROOT="${0:A:h:h}"
OUT=${1:?usage: tools/ios-motion.sh out.mov}
cd "$ROOT/tools/ios-reference"
UDID=${UDID:-$(xcrun simctl list devices available | awk -F'[()]' '/iPhone 18 Pro Max/ {print $2; exit}')}
xcrun simctl boot "$UDID" 2>/dev/null || true
xcrun simctl bootstatus "$UDID" -b >/dev/null
xcodegen -q
xcodebuild build-for-testing -quiet -project OrchardReference.xcodeproj -scheme Shots \
  -destination "id=$UDID" -derivedDataPath "$HOME/Library/Developer/Orchard/ios-reference"
xcrun simctl io "$UDID" recordVideo --codec=h264 --force "$OUT" &
REC=$!
sleep 2
xcodebuild test-without-building -quiet -project OrchardReference.xcodeproj -scheme Shots \
  -destination "id=$UDID" -derivedDataPath "$HOME/Library/Developer/Orchard/ios-reference" \
  -only-testing:Shots/ReferenceShots/test20Motion 2>&1 | grep -E "error|passed|failed" || true
kill -INT $REC
wait $REC 2>/dev/null || true
echo "recorded $OUT"
