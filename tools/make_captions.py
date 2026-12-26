#!/usr/bin/env python3
"""Captions that follow the voice, timed from the voice itself.

A character-length estimate inside a block drifts by seconds (measured: up to
4.1 s in a 2.5 minute block). So each block's audio is aligned with a speech
recogniser that returns word timings, the recogniser's words are matched to the
block's own sentences, and the cue for a sentence takes the time the voice
actually reached it. The cue text is always the book's text, never the
recogniser's.

  python3 tools/make_captions.py a-christmas-carol en /workspace/acarol /workspace/acarol/blocks
"""
import glob, json, os, re, subprocess, sys, time

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SLUG = sys.argv[1] if len(sys.argv) > 1 else "a-christmas-carol"
LANG = sys.argv[2] if len(sys.argv) > 2 else "en"
AUDIO_SRC = sys.argv[3] if len(sys.argv) > 3 else "/workspace/acarol"
TEXT_SRC = sys.argv[4] if len(sys.argv) > 4 else "/workspace/acarol/blocks"

MAX_CUE = 9.0        # seconds a single caption stays up before it is split
MODEL = "base.en" if LANG == "en" else "base"
RANGE = os.environ.get("BLOCKS", "")
PART = os.environ.get("PART", "")


def dur(f):
    return float(subprocess.run(["ffprobe", "-v", "error", "-show_entries",
                                 "format=duration", "-of", "csv=p=0", f],
                                capture_output=True, text=True).stdout)


def norm(w):
    return re.sub(r"[^\w']", "", w.lower())


def words_of(s):
    return [norm(w) for w in re.findall(r"[\w']+", s, flags=re.UNICODE)]


def sentences(t):
    parts = re.split(r"(?<=[.!?\u061f\u06d4])\s+", t)
    return [p.strip() for p in parts if p.strip()]


def stamp(t):
    h = int(t // 3600); m = int((t % 3600) // 60); s = t % 60
    return "%02d:%02d:%06.3f" % (h, m, s)


def main():
    from faster_whisper import WhisperModel
    nar = json.load(open(os.path.join(ROOT, "tools", "narration.json")))
    entry = nar[SLUG]
    track = next((t for t in entry["tracks"] if t["lang"] == LANG), None)
    if track is None:
        raise SystemExit("no %s track for %s" % (LANG, SLUG))
    book = os.path.join(ROOT, track["file"])
    chapters = track["chapters"]

    model = WhisperModel(MODEL, device="cpu", compute_type="int8")
    cues, wall, worst, total_matched, total_sents = [], 0.0, 0.0, 0, 0

    for ci, ch in enumerate(chapters):
        c_start, c_dur = ch["s"], ch["d"]
        texts = sorted(glob.glob(os.path.join(TEXT_SRC, "stave%d" % (ci + 1), "*.txt")))
        if not texts:
            print("chapter %d: no text, skipped" % (ci + 1))
            continue
        # one text per block; a block the voice split in three keeps one text
        blocks = [open(p, encoding="utf-8").read() for p in texts]
        blk_files = sorted(glob.glob(os.path.join(AUDIO_SRC, "s%d" % (ci + 1), "**", "s%d-*.mp3" % (ci + 1)), recursive=True))
        blk_durs = [dur(f) for f in blk_files]
        # fold split parts back onto their parent text (016a/b/c -> 016)
        folded, i = [], 0
        for b in blk_durs:
            folded.append(b)
        while len(folded) > len(blocks):
            # merge the shortest neighbour pair that shares a block number
            best = None
            for k in range(len(blk_files) - 1):
                a, b = blk_files[k], blk_files[k + 1]
                na, nb = os.path.basename(a)[3:6], os.path.basename(b)[3:6]
                if na == nb and (best is None or blk_durs[k] + blk_durs[k + 1] < best[0]):
                    best = (blk_durs[k] + blk_durs[k + 1], k)
            if not best:
                break
            _, k = best
            folded[k:k + 2] = [folded[k] + folded[k + 1]]
            blk_files[k:k + 2] = [blk_files[k]]
        off = 0.0
        lo, hi = (0, 10**6)
        if RANGE:
            a, b = RANGE.split("-")
            lo, hi = int(a), int(b)
        for bi, (btext, bdur) in enumerate(zip(blocks, folded), 1):
            if not (lo <= bi <= hi):
                off += bdur
                continue
            t0 = time.time()
            subprocess.run(["ffmpeg", "-v", "error", "-y", "-ss", str(c_start + off),
                            "-t", str(bdur + 1), "-i", book, "-ac", "1", "-ar", "16000",
                            "-c:a", "pcm_s16le", "/tmp/cap.wav"], check=True)
            segs, _ = model.transcribe("/tmp/cap.wav", word_timestamps=True,
                                       beam_size=1, language=LANG, vad_filter=False)
            ws = [(w.start, w.end, norm(w.word)) for s in segs for w in (s.words or []) if norm(w.word)]
            wall += time.time() - t0

            sents = sentences(btext)
            total = sum(len(s) for s in sents) or 1
            prop, acc = [], 0
            for s in sents:
                prop.append(acc / total * bdur); acc += len(s)

            # match each sentence's opening words in the recognised stream, in order
            times, j = [], 0
            for k, s in enumerate(sents):
                key = words_of(s)[:3]
                found = None
                if key:
                    for idx in range(j, len(ws) - len(key) + 1):
                        if [w[2] for w in ws[idx:idx + len(key)]] == key:
                            found = idx; break
                if found is None:
                    times.append(None)
                else:
                    j = found
                    times.append(c_start + off + ws[found][0])
                    total_matched += 1
                    worst = max(worst, abs(ws[found][0] - prop[k]))
                total_sents += 1

            # anything unmatched takes a proportional time between its neighbours
            for k in range(len(times)):
                if times[k] is None:
                    prev = next((times[x] for x in range(k - 1, -1, -1) if times[x] is not None), c_start + off)
                    nxt = next((times[x] for x in range(k + 1, len(times)) if times[x] is not None), c_start + off + bdur)
                    times[k] = prev + (nxt - prev) * (prop[k] - (prop[k - 1] if k else 0)) / max(1e-6, ((prop[k + 1] if k + 1 < len(prop) else bdur) - (prop[k - 1] if k else 0)))

            for k, s in enumerate(sents):
                start = times[k]
                end = times[k + 1] if k + 1 < len(times) else c_start + off + bdur
                if end - start > MAX_CUE:
                    # split a long sentence into even pieces of the same words
                    ws_s = s.split()
                    n = int((end - start) / MAX_CUE) + 1
                    step = max(1, len(ws_s) // n)
                    for p in range(0, len(ws_s), step):
                        a = start + (end - start) * p / len(ws_s)
                        b = start + (end - start) * min(len(ws_s), p + step) / len(ws_s)
                        cues.append((a, b, " ".join(ws_s[p:p + step])))
                else:
                    cues.append((start, end, s))
            off += bdur
        print("chapter %d: %d cues, %.1fs of audio" % (ci + 1, len(cues), off))

    if PART:
        json.dump(cues, open(PART, "w"))
        print("part written: %s, %d cues, aligned %d of %d, worst drift %.2fs, wall %.1fs"
              % (PART, len(cues), total_matched, total_sents, worst, wall))
        return

    out = os.path.join(ROOT, "captions", SLUG + "." + LANG + ".vtt")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", encoding="utf-8") as f:
        f.write("WEBVTT\n\n")
        for a, b, txt in cues:
            f.write("%s --> %s\n%s\n\n" % (stamp(a), stamp(b), txt))
    print("wrote %s: %d cues" % (out, len(cues)))
    print("aligned %d of %d sentences; worst drift against a character estimate: %.2fs; wall %.1fs"
          % (total_matched, total_sents, worst, wall))


if __name__ == "__main__":
    main()
