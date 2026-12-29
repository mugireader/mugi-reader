#!/usr/bin/env python3
"""Builds deterministic test fixtures into tools/fixtures/out/ (design §7).

- ja-test-dict.zip, ja-test-freq.zip, ja-test-pitch.zip: tiny Yomitan dictionaries (format 3).
- zh-test-dict.zip: tiny Chinese dictionary, CC-CEDICT style (pinyin readings).
- cues.mkv: 20 s test video with an embedded Japanese SRT track; cues.zh.srt and cues.en.srt next to it.
- plain.mp4: the same video and Japanese track as MP4 text, which the app cannot index (ADR-0005).

Zip entries use a fixed timestamp so the bytes are the same on every run.
Requires ffmpeg on PATH for the video.
"""
import json, os, subprocess, sys, zipfile

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "out")
FIXED = (2026, 1, 1, 0, 0, 0)

def write_zip(name, files):
    path = os.path.join(OUT, name)
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
        for fname in sorted(files):
            info = zipfile.ZipInfo(fname, FIXED)
            info.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(info, json.dumps(files[fname], ensure_ascii=False, separators=(",", ":")))
    return path

def index(title):
    return {"title": title, "revision": "1", "format": 3, "sequenced": True}

JA_TERMS = [
    # expression, reading, definitionTags, rules, score, glossary, sequence, termTags
    ["食べる", "たべる", "v1", "v1", 100, ["to eat"], 1, ""],
    ["学校", "がっこう", "n", "", 90, ["school"], 2, ""],
    ["学", "がく", "n", "", 10, ["learning"], 3, ""],
    ["今日", "きょう", "n", "", 80, ["today"], 4, ""],
    ["行く", "いく", "v5k-s", "v5", 95, ["to go"], 5, ""],
    ["天気", "てんき", "n", "", 70, [{"type": "structured-content", "content": [
        {"tag": "span", "style": {"fontWeight": "bold"}, "content": "weather"},
        {"tag": "br"}, "the state of the sky"]}], 6, ""],
]
ZH_TERMS = [
    ["吃", "chī", "", "", 100, ["to eat"], 1, ""],
    ["吃饭", "chī fàn", "", "", 90, ["to have a meal"], 2, ""],
    ["我们", "wǒ men", "", "", 95, ["we; us"], 3, ""],
    ["走", "zǒu", "", "", 80, ["to walk; to go"], 4, ""],
    ["学校", "xué xiào", "", "", 85, ["school"], 5, ""],
]

def dicts():
    write_zip("ja-test-dict.zip", {"index.json": index("MugiTest JA"), "term_bank_1.json": JA_TERMS,
                                   "tag_bank_1.json": [["v1", "partOfSpeech", 0, "Ichidan verb", 0], ["n", "partOfSpeech", 0, "noun", 0]]})
    write_zip("ja-test-freq.zip", {"index.json": index("MugiTest Freq"), "term_meta_bank_1.json": [
        ["食べる", "freq", 1234], ["学校", "freq", 456], ["今日", "freq", 89]]})
    write_zip("ja-test-pitch.zip", {"index.json": index("MugiTest Pitch"), "term_meta_bank_1.json": [
        ["食べる", "pitch", {"reading": "たべる", "pitches": [{"position": 2}]}],
        ["学校", "pitch", {"reading": "がっこう", "pitches": [{"position": 0}]}]]})
    write_zip("zh-test-dict.zip", {"index.json": index("MugiTest ZH"), "term_bank_1.json": ZH_TERMS})

JA_CUES = [(2, 4, "今日は学校に行く"), (6, 8, "ご飯を食べた"), (10, 12, "いい天気ですね")]
ZH_CUES = [(2, 4, "我们走吧"), (6, 8, "我们吃饭"), (10, 12, "学校很大")]
EN_CUES = [(2, 4, "Let's go"), (6, 8, "We eat"), (10, 12, "The school is big")]

ASS_HEADER = """[Script Info]
ScriptType: v4.00+
PlayResX: 640
PlayResY: 360

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Default,Arial,20,&H00FFFFFF,&H000000FF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,1,0,2,10,10,10,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""

def srt(cues):
    def t(s): return f"00:00:{s:02d},000"
    return "".join(f"{i}\n{t(a)} --> {t(b)}\n{text}\n\n" for i, (a, b, text) in enumerate(cues, 1))

def video():
    ja = os.path.join(OUT, "cues.ja.embedded.srt")
    open(ja, "w", encoding="utf-8").write(srt(JA_CUES))
    open(os.path.join(OUT, "cues.zh.srt"), "w", encoding="utf-8").write(srt(ZH_CUES))
    open(os.path.join(OUT, "cues.en.srt"), "w", encoding="utf-8").write(srt(EN_CUES))
    mkv = os.path.join(OUT, "cues.mkv")
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y",
                    "-f", "lavfi", "-i", "testsrc2=size=640x360:rate=24:duration=20",
                    "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=44100:duration=20",
                    "-i", ja, "-map", "0:v", "-map", "1:a", "-map", "2:s",
                    "-c:v", "libx264", "-preset", "veryfast", "-pix_fmt", "yuv420p", "-g", "24",
                    "-c:a", "aac", "-c:s", "srt", "-metadata:s:s:0", "language=jpn",
                    "-fflags", "+bitexact", "-flags:v", "+bitexact", "-flags:a", "+bitexact", mkv], check=True)
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", mkv, "-map", "0", "-c", "copy", "-c:s", "mov_text",
                    "-metadata:s:s:0", "language=jpn", "-fflags", "+bitexact", os.path.join(OUT, "plain.mp4")], check=True)
    # Second file: an ASS track (Chinese, with override tags) and an SRT track, to test multi-track reading.
    ass = os.path.join(OUT, "multi.zh.ass")
    open(ass, "w", encoding="utf-8").write(ASS_HEADER + "".join(
        f"Dialogue: 0,0:00:{a:02d}.00,0:00:{b:02d}.50,Default,,0,0,0,,{{\\an8}}{text}\\N第二行\n" for a, b, text in ZH_CUES))
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y",
                    "-f", "lavfi", "-i", "testsrc2=size=320x180:rate=24:duration=14",
                    "-i", ass, "-i", ja, "-map", "0:v", "-map", "1:s", "-map", "2:s",
                    "-c:v", "libx264", "-preset", "veryfast", "-pix_fmt", "yuv420p",
                    "-c:s:0", "ass", "-c:s:1", "srt",
                    "-metadata:s:s:0", "language=chi", "-metadata:s:s:0", "title=简体",
                    "-metadata:s:s:1", "language=jpn",
                    "-fflags", "+bitexact", "-flags:v", "+bitexact", os.path.join(OUT, "multi.mkv")], check=True)
    os.remove(ass)
    os.remove(ja)

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    dicts()
    if "--no-video" not in sys.argv:
        video()
    print("\n".join(sorted(os.listdir(OUT))))
