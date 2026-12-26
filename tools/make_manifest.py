#!/usr/bin/env python3
"""Write library/books.json from the book pages themselves.

The app renders the library natively, so it needs the books as data rather than
as HTML. Every field here is read out of the generated book page: nothing is
invented and nothing is hand-kept. Run it after tools/build_site.py.

  python3 tools/make_manifest.py
"""
import html
import json
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SITE = "https://noah-hayes-dev.github.io"
LIB = os.path.join(ROOT, "library")


def one(pattern, text, group=1, default=""):
    m = re.search(pattern, text, re.S)
    return html.unescape(m.group(group)).strip() if m else default


def clean(s):
    return re.sub(r"\s+", " ", html.unescape(s or "")).strip()


def parse(path, slug):
    t = open(path, encoding="utf-8").read()
    title = clean(one(r"<h1>(.*?)</h1>", t))
    byline = clean(one(r'<p class="byline">(.*?)</p>', t))
    author = byline.split("·")[0].strip() if byline else ""
    cover = one(r'<div class="cover"><img src="([^"]+)"', t)
    blurb = clean(one(r'<div class="desc"><p>(.*?)</p>', t))
    category = clean(one(r'<a class="tag" href="/waqt/library/c/[^"]+/">.*?</span>(.*?)</a>', t))
    audio = one(r'<audio[^>]*src="([^"]+\.mp3)"', t)
    audio_label = clean(one(r'<b>(Narrated[^<]*)</b>', t))
    first_lines = clean(one(r'<blockquote class="first">.*?</span>(.*?)</blockquote>', t))

    chapters = []
    toc = one(r'<section class="toc">(.*?)</section>', t)
    for m in re.finditer(
        r'<li><a href="(/waqt/library/b/[^"]+/read/\d+/)"><span class="num">(\d+)</span>'
        r'<span class="t">(.*?)</span></a></li>', toc, re.S):
        chapters.append({"n": int(m.group(2)), "title": clean(m.group(3)), "path": m.group(1)})

    # chapter marks inside a single recording, when the page has them
    marks = []
    for m in re.finditer(
        r'data-start="(\d+)"[^>]*data-title="([^"]*)"', t):
        marks.append({"start": int(m.group(1)), "title": clean(m.group(2))})

    return {
        "slug": slug,
        "title": title,
        "author": author,
        "category": category,
        "blurb": blurb,
        "firstLines": first_lines,
        "cover": SITE + cover if cover.startswith("/") else cover,
        "page": SITE + f"/waqt/library/b/{slug}/",
        "audio": (SITE + audio) if audio.startswith("/") else (audio or ""),
        "audioLabel": audio_label,
        "marks": marks,
        "chapters": chapters,
    }


def main():
    books = []
    base = os.path.join(LIB, "b")
    for slug in sorted(os.listdir(base)):
        page = os.path.join(base, slug, "index.html")
        if os.path.isfile(page):
            b = parse(page, slug)
            if b["title"]:
                books.append(b)
    out = {"site": SITE + "/waqt", "count": len(books), "books": books}
    for dest in (os.path.join(LIB, "books.json"), os.path.join(ROOT, "app/src/main/assets/books.json")):
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        with open(dest, "w", encoding="utf-8") as f:
            json.dump(out, f, ensure_ascii=False, separators=(",", ":"))
        print(dest, os.path.getsize(dest), "bytes")
    print("books:", len(books), "with chapters:", sum(1 for b in books if b["chapters"]),
          "with audio:", sum(1 for b in books if b["audio"]))
    print("sample:", json.dumps(books[0], ensure_ascii=False)[:300])


if __name__ == "__main__":
    main()
