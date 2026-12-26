#!/usr/bin/env python3
"""Write films/films.json from the films pages themselves.

The app lists films natively and plays them in a native player, so it needs the
films as data. Each card on films/index.html gives the title, who wrote the
book, the line and the length; the film's own page gives the video and poster.
"""
import html
import json
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SITE = "https://noah-hayes-dev.github.io"


def clean(s):
    return re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", "", s or ""))).strip()


def one(pattern, text, group=1):
    m = re.search(pattern, text, re.S)
    return clean(m.group(group)) if m else ""


def main():
    index = open(os.path.join(ROOT, "films", "index.html"), encoding="utf-8").read()
    films = []
    for m in re.finditer(r'<a class="card" href="\./([^/"]+)/">(.*?)</a>', index, re.S):
        slug, card = m.group(1), m.group(2)
        page_path = os.path.join(ROOT, "films", slug, "index.html")
        video = poster = sub = ""
        if os.path.isfile(page_path):
            page = open(page_path, encoding="utf-8").read()
            video = one(r'<video[^>]*src="([^"]+)"', page)
            poster = one(r'og:image" content="([^"]+)"', page)
            sub = one(r'<p class="sub">(.*?)</p>', page)
        films.append({
            "slug": slug,
            "title": one(r"<h2>(.*?)</h2>", card),
            "by": one(r'<p class="au">(.*?)</p>', card),
            "sub": sub,
            "line": one(r'<p class="line">(.*?)</p>', card),
            "length": one(r'<p class="meta"><span>(.*?)</span>', card),
            "poster": poster,
            "video": ((SITE + video) if video.startswith("/")
                      else video if video.startswith("http")
                      else (SITE + "/waqt/films/" + slug + "/" + video) if video
                      else ""),
            "page": SITE + "/waqt/films/" + slug + "/",
        })
    out = {"site": SITE + "/waqt", "count": len(films), "films": films}
    for dest in (os.path.join(ROOT, "films", "films.json"), os.path.join(ROOT, "app/src/main/assets/films.json")):
        with open(dest, "w", encoding="utf-8") as f:
            json.dump(out, f, ensure_ascii=False, separators=(",", ":"))
        print(dest, os.path.getsize(dest))
    print(json.dumps(films, ensure_ascii=False, indent=1)[:700])


if __name__ == "__main__":
    main()
