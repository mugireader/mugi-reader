#!/usr/bin/env python3
"""Downloads the dictionaries the app ships with into app/bundled/dicts/<profile>/ (gitignored).

Pinned by SHA-256 so a build is reproducible. To update, change the URL and hash together.
- Jitendex (Japanese-English, Hoshi Reader's recommended Yomitan dictionary). CC BY-SA 4.0, Stephen Kraus.
- CC-CEDICT for Yomitan (Chinese-English, pinyin). CC BY-SA 4.0 data (MDBG), MIT converter by MarvNC.
"""
import hashlib, os, sys, urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "app", "bundled", "dicts")
DICTS = [
    ("ja", "jitendex-yomitan.zip",
     "https://github.com/stephenmk/stephenmk.github.io/releases/download/2026.11.23.0/jitendex-yomitan.zip",
     "18d1821d46047dcdeebe6d57a5bd2aade2490fe18251ff1159d584b93a035e1e"),
    ("zh", "CC-CEDICT.zip",
     "https://github.com/MarvNC/cc-cedict-yomitan/releases/download/2026-12-27/CC-CEDICT.zip",
     "ba08e39df7aae654a6b9d7165e2e51df4d65a365b300748ed7ff99f3529ad1d6"),
]

def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()

for profile, name, url, digest in DICTS:
    target = os.path.join(OUT, profile, name)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    if os.path.exists(target) and sha256(target) == digest:
        print("ok", target)
        continue
    print("downloading", url)
    urllib.request.urlretrieve(url, target + ".part")
    got = sha256(target + ".part")
    if got != digest:
        os.remove(target + ".part")
        sys.exit(f"hash mismatch for {name}: {got}")
    os.replace(target + ".part", target)
    print("ok", target)
