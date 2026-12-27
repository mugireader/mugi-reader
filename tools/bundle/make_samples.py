#!/usr/bin/env python3
"""Cuts short sample clips with their subtitles from the owner's own media into app/bundled/samples/.

The clips are copyrighted episodes: they are for the owner's personal build only. app/bundled/ is
gitignored, so nothing cut here reaches the public repository.

Each clip starts exactly on a video keyframe so the streams can be copied without re-encoding, and the
subtitles are shifted by that keyframe time (so cue timing stays frame-exact).
Usage: make_samples.py [--media /mnt/media]
"""
import argparse, os, re, subprocess

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "app", "bundled", "samples")
DURATION = 50.0

SAMPLES = [
    {   # Japanese, Netflix subtitles. Dialogue-dense minute picked by cue count.
        "name": "Brush Up Life EP01 (sample)",
        "video": "drama/Brush Up Life/Brush.Up.Life.EP01.1080p.NF.WEB-DL.DDP2.0.H.264-MagicStar.mkv",
        "around": 659,
        "subs": {"ja": ".Jpn.srt", "en": ".Eng.srt"},
    },
    {   # Mandarin, the owner's Bad Kids setup: Chinese scanned, English as the second line.
        "name": "The Bad Kids E01 (sample)",
        "video": "drama/【高清剧集网 www.BTHDTV.com】隐秘的角落[全12集][国语配音+中文字幕].The.Bad.Kids.E01-E12.2020.1080p.WEB-DL.x265.AC3-BitsTV/The.Bad.Kids.2020.E01.2020.1080p.WEB-DL.x265.10bit.AC3-BitsTV.mkv",
        "around": 1400,
        "subs": {"zh": ".zh.srt", "en": ".en.srt"},
    },
]

TIME = re.compile(r"(\d+):(\d+):(\d+)[,.](\d+)\s*-->\s*(\d+):(\d+):(\d+)[,.](\d+)")

def keyframe_before(path, t):
    out = subprocess.check_output(["ffprobe", "-v", "error", "-read_intervals", f"{t - 12}%+14", "-select_streams", "v:0",
                                   "-skip_frame", "nokey", "-show_entries", "frame=pts_time", "-of", "csv=p=0", path]).decode()
    kfs = [float(x.strip(",")) for x in out.split() if x.strip(",") and float(x.strip(",")) <= t]
    return max(kfs)

def fmt(sec):
    ms = max(0, round(sec * 1000))
    return f"{ms // 3600000:02d}:{ms // 60000 % 60:02d}:{ms // 1000 % 60:02d},{ms % 1000:03d}"

def cut_srt(src, dst, start, dur):
    text = open(src, encoding="utf-8-sig", errors="replace").read().replace("\r", "")
    blocks, n = [], 0
    for b in re.split(r"\n\s*\n", text):
        m = TIME.search(b)
        if not m:
            continue
        g = list(map(int, m.groups()))
        s = g[0] * 3600 + g[1] * 60 + g[2] + g[3] / 1000 - start
        e = g[4] * 3600 + g[5] * 60 + g[6] + g[7] / 1000 - start
        body = b[m.end():].strip()
        if s < 0 or s >= dur or not body:
            continue
        n += 1
        blocks.append(f"{n}\n{fmt(s)} --> {fmt(min(e, dur))}\n{body}\n")
    open(dst, "w", encoding="utf-8").write("\n".join(blocks))
    return n

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--media", default="/mnt/media")
    args = ap.parse_args()
    os.makedirs(OUT, exist_ok=True)
    for s in SAMPLES:
        src = os.path.join(args.media, s["video"])
        start = keyframe_before(src, s["around"])
        base = os.path.join(OUT, s["name"])
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-ss", f"{start:.6f}", "-i", src, "-t", str(DURATION),
                        "-map", "0:v:0", "-map", "0:a:0", "-c", "copy", "-avoid_negative_ts", "make_zero",
                        "-metadata", f"title={s['name']}", base + ".mkv"], check=True)
        # The muxer puts the first keyframe slightly after 0; subtract that so subtitles match frames exactly.
        vstart = float(subprocess.check_output(["ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries",
                                                "stream=start_time", "-of", "csv=p=0", base + ".mkv"]).decode().strip())
        shift = start - vstart
        stem = src[: -len(".mkv")]
        counts = {lang: cut_srt(stem + suffix, f"{base}.{lang}.srt", shift, DURATION) for lang, suffix in s["subs"].items()}
        print(f"{s['name']}: start {start:.3f} s, video starts at {vstart:.3f}, {os.path.getsize(base + '.mkv') // 1024} KB, cues {counts}")

if __name__ == "__main__":
    main()
