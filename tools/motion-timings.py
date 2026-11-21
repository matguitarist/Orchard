#!/usr/bin/env python3
"""Times the motions in a screen recording (S-038): iOS from tools/ios-motion.sh, the Pixel from adb screenrecord.

Usage: tools/motion-timings.py video.mov

Each motion is a run of frames that differ from the one before. For each, prints when it starts, how long it
moves, and when it is 50 %, 90 % and 98 % of the way from its first frame to its last (by mean pixel difference
to the last frame), so a spring's timing can be read and matched. The status bar is cropped off: its clock moves.
"""
import argparse
import subprocess
import sys

import numpy as np

WIDTH = 120


def frames(path: str):
    """Every frame as recorded (the simulator writes frames only when the screen changes), with its time."""
    probe = subprocess.run(
        ["ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "stream=width,height", "-of", "csv=p=0", path],
        capture_output=True, text=True, check=True,
    ).stdout.strip().split(",")
    w, h = int(probe[0]), int(probe[1])
    out_h = int(round(h * 0.88 * WIDTH / w / 2)) * 2
    raw = subprocess.run(
        ["ffmpeg", "-v", "error", "-i", path, "-fps_mode", "passthrough", "-vf",
         f"crop=iw:ih*0.88:0:ih*0.06,scale={WIDTH}:{out_h},format=gray", "-f", "rawvideo", "-"],
        capture_output=True, check=True,
    ).stdout
    times = subprocess.run(
        ["ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "frame=best_effort_timestamp_time",
         "-of", "csv=p=0", path],
        capture_output=True, text=True, check=True,
    ).stdout.split()
    times = [x.strip(",") for x in times]
    t = np.array([float(x) if x not in ("", "N/A") else np.nan for x in times])
    t[np.isnan(t)] = 0.0
    f = np.frombuffer(raw, dtype=np.uint8).reshape(-1, out_h, WIDTH).astype(np.float32)
    n = min(len(f), len(t))
    # simctl's recordings can store frames out of time order.
    order = np.argsort(t[:n], kind="stable")
    return f[:n][order], t[:n][order]


def segments(diff: np.ndarray, t: np.ndarray):
    """Runs of changing frames; a pause over 120 ms, or a frame that doesn't change, ends one."""
    threshold = 0.4
    runs, start = [], None
    for i, d in enumerate(diff):
        moving = d > threshold and (t[i + 1] - t[i]) < 0.12
        if moving and start is None:
            start = i
        elif not moving and start is not None:
            runs.append((start, i - 1))
            start = None
    if start is not None:
        runs.append((start, len(diff) - 1))
    return [(s, e) for s, e in runs if t[e + 1] - t[s] >= 0.05], threshold


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("video")
    args = parser.parse_args()
    f, t = frames(args.video)
    if len(f) < 3:
        sys.exit("no frames")
    diff = np.abs(np.diff(f, axis=0)).mean(axis=(1, 2))
    runs, threshold = segments(diff, t)
    print(f"{len(f)} frames, motion threshold {threshold:.2f}")
    print(f"{'start s':>8} {'moves ms':>9} {'50% ms':>7} {'90% ms':>7} {'98% ms':>7}")
    for s, e in runs:
        # diff[i] is between frames i and i + 1: the motion runs from frame s to frame e + 1.
        first, last = f[s], f[e + 1]
        total = np.abs(first - last).mean()
        marks = []
        for p in (0.5, 0.9, 0.98):
            at = next((i for i in range(s, e + 2) if 1 - np.abs(f[i] - last).mean() / max(total, 1e-6) >= p), e + 1)
            marks.append((t[at] - t[s]) * 1000)
        print(f"{t[s]:8.2f} {(t[e + 1] - t[s]) * 1000:9.0f} {marks[0]:7.0f} {marks[1]:7.0f} {marks[2]:7.0f}")


if __name__ == "__main__":
    main()
