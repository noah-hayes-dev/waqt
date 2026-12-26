#!/usr/bin/env python3
"""Write library/text/<slug>.json: each book's chapters as plain paragraphs.

The reader paginates natively, so it needs the words as data, not as a page to
render. Every paragraph is taken from the read pages the shelf already builds;
nothing is retyped. Run after tools/build_site.py and tools/make_manifest.py.
"""
import html
import json
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LIB = os.path.join(ROOT, "library")
OUT = os.path.join(LIB, "text")


def text_of(fragment):
    fragment = re.sub(r"<[^>]+>", "", fragment)
    return re.sub(r"\s+", " ", html.unescape(fragment)).strip()


def chapter(path, author, book_title):
    t = open(path, encoding="utf-8").read()
    body = t.split('<article class="read">', 1)[-1].split('<nav class="pager2">', 1)[0]
    paras = []
    for m in re.finditer(r"<p([^>]*)>(.*?)</p>", body, re.S):
        attrs, inner = m.group(1), m.group(2)
        if 'class="crumbs"' in attrs or 'class="from"' in attrs:
            continue
        s = text_of(inner)
        if not s or s in (author, book_title):
            continue
        paras.append(s)
    return paras


def main():
    os.makedirs(OUT, exist_ok=True)
    manifest = json.load(open(os.path.join(LIB, "books.json"), encoding="utf-8"))
    total = 0
    words = 0
    for book in manifest["books"]:
        slug = book["slug"]
        chapters = []
        for ch in book["chapters"]:
            rel = ch["path"].lstrip("/")
            if rel.startswith("waqt/"):
                rel = rel[len("waqt/"):]
            page = os.path.join(ROOT, rel, "index.html")
            if not os.path.isfile(page):
                continue
            paras = chapter(page, book["author"], book["title"])
            if not paras:
                continue
            chapters.append({"n": ch["n"], "title": ch["title"], "paragraphs": paras})
            words += sum(len(p.split()) for p in paras)
        if chapters:
            dest = os.path.join(OUT, slug + ".json")
            with open(dest, "w", encoding="utf-8") as f:
                json.dump({"slug": slug, "title": book["title"], "author": book["author"],
                           "chapters": chapters}, f, ensure_ascii=False, separators=(",", ":"))
            total += 1
    size = sum(os.path.getsize(os.path.join(OUT, f)) for f in os.listdir(OUT))
    print("books written:", total, "files:", len(os.listdir(OUT)), "bytes:", size, "words:", words)


if __name__ == "__main__":
    main()
