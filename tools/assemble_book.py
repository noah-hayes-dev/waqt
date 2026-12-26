#!/usr/bin/env python3
"""Assemble one book's narration blocks into one file with chapter markers.

Every block is joined in name order, each stave is one chapter, and the chapter
marks are written into the file itself (ID3 CHAP frames), so the same file
plays start to finish in a podcast app and lets the site's player seek to a
chapter. tools/narration.json is updated from the measured audio, never typed.

  python3 tools/assemble_book.py a-christmas-carol /path/to/blocks [--write-json]
"""
import glob, json, os, re, subprocess, sys, tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SLUG = sys.argv[1] if len(sys.argv) > 1 else "a-christmas-carol"
SRC = sys.argv[2] if len(sys.argv) > 2 else "/workspace/acarol/stave1"
WRITE = "--write-json" in sys.argv

CHAPTERS = [
    (1, "Stave One: Marley's Ghost"),
    (2, "Stave Two: The First of the Three Spirits"),
    (3, "Stave Three: The Second of the Three Spirits"),
    (4, "Stave Four: The Last of the Spirits"),
    (5, "Stave Five: The End of It"),
]


def run(args):
    r = subprocess.run(args, capture_output=True, text=True)
    if r.returncode:
        raise SystemExit("ffmpeg failed: %s\n%s" % (" ".join(args[:6]), r.stderr[-800:]))
    return r.stdout


def duration(path):
    out = run(["ffprobe", "-v", "error", "-show_entries", "format=duration",
               "-of", "csv=p=0", path])
    return float(out.strip())


def main():
    out_dir = os.path.join(ROOT, "audio", SLUG)
    os.makedirs(out_dir, exist_ok=True)
    tmp = tempfile.mkdtemp(prefix="asm-")
    chapters, joined = [], []

    for n, title in CHAPTERS:
        parts = sorted(glob.glob(os.path.join(SRC, "**", "s%d-*.mp3" % n), recursive=True))
        if not parts:
            print("stave %d: no blocks, skipped" % n)
            continue
        # one encode per stave: join its blocks once, into a wav, so the final
        # file is encoded a single time and the joins carry no encoder padding
        wav = os.path.join(tmp, "stave%d.wav" % n)
        lst = os.path.join(tmp, "stave%d.txt" % n)
        with open(lst, "w") as f:
            for p in parts:
                f.write("file '%s'\n" % p)
        run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", lst,
             "-ac", "1", "-ar", "24000", "-c:a", "pcm_s16le", wav])
        d = duration(wav)
        chapters.append({"t": title, "s": round(sum(c["d"] for c in chapters), 3), "d": round(d, 3)})
        joined.append(wav)
        print("stave %d: %d blocks, %.1fs" % (n, len(parts), d))

    if not joined:
        raise SystemExit("nothing to assemble")

    lst = os.path.join(tmp, "all.txt")
    with open(lst, "w") as f:
        for p in joined:
            f.write("file '%s'\n" % p)

    out = os.path.join(out_dir, SLUG + ".mp3")
    total = sum(c["d"] for c in chapters)
    meta = os.path.join(tmp, "meta.txt")
    lines = [";FFMETADATA1", "title=%s" % json.load(open(os.path.join(ROOT, "tools", "narration.json")))[SLUG]["title"],
             "album=Waqt", "artist=%s" % json.load(open(os.path.join(ROOT, "tools", "narration.json")))[SLUG]["author"]]
    for c in chapters:
        lines += ["[CHAPTER]", "TIMEBASE=1/1000", "START=%d" % int(c["s"] * 1000),
                  "END=%d" % int((c["s"] + c["d"]) * 1000), "title=%s" % c["t"].replace("=", "")]
    open(meta, "w").write("\n".join(lines) + "\n")

    run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", lst,
         "-i", meta, "-map_metadata", "1", "-map", "0:a",
         "-c:a", "libmp3lame", "-b:a", "64k", "-ac", "1", "-ar", "24000",
         "-id3v2_version", "3", "-write_id3v1", "1", out])

    real = duration(out)
    print("wrote %s  %.1f MB  %s (measured %.0fs, chapters say %.0fs)"
          % (out, os.path.getsize(out) / 1e6, "%.2f min" % (real / 60), real, total))

    probe = run(["ffprobe", "-v", "error", "-show_chapters", "-of", "csv=p=0", out])
    print("chapters in file:\n%s" % probe.strip())

    if WRITE:
        path = os.path.join(ROOT, "tools", "narration.json")
        data = json.load(open(path))
        e = data[SLUG]
        e["file"] = "audio/%s/%s.mp3" % (SLUG, SLUG)
        e["bytes"] = os.path.getsize(out)
        e["seconds"] = int(round(real))
        e["chapters"] = chapters
        e["ready"] = len(chapters) == len(CHAPTERS)
        json.dump(data, open(path, "w"), indent=1, ensure_ascii=False)
        print("narration.json updated (ready=%s)" % e["ready"])


if __name__ == "__main__":
    main()
