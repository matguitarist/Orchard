# The benchmark copy keeps its class names, so the baseline profile it records (tools/baseline-profile.sh)
# names Orchard's real classes; R8 maps them again when it shrinks the release and daily builds.
-dontobfuscate
