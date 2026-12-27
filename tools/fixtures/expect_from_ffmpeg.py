#!/usr/bin/env python3
"""Prints "trackNumber count firstStartMs lastStartMs" per text subtitle track of a Matroska file, from one
ffprobe pass over its packets. Used by MatroskaRealFileTest (ADR-0005) to cross-check the Kotlin reader.
Matroska track numbers are taken as ffprobe stream index + 1, which holds for files from mkvmerge and ffmpeg."""
import json, subprocess, sys, collections
f = sys.argv[1]
info = json.loads(subprocess.check_output(["ffprobe", "-v", "error", "-show_streams", "-of", "json", f]))
text = {s["index"] for s in info["streams"] if s.get("codec_type") == "subtitle"
        and s.get("codec_name") in ("ass", "ssa", "subrip", "webvtt", "text")}
out = subprocess.check_output(["ffprobe", "-v", "error", "-select_streams", "s",
                               "-show_entries", "packet=stream_index,pts_time", "-of", "csv=p=0", f]).decode()
starts = collections.defaultdict(list)
for line in out.split():
    idx, _, t = line.partition(",")
    if t and t != "N/A" and int(idx) in text:
        starts[int(idx)].append(round(float(t) * 1000))
for idx in sorted(starts):
    s = sorted(starts[idx])
    print(idx + 1, len(s), s[0], s[-1])
