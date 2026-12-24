#!/usr/bin/env python3
"""Builds the README pictures from raw screenshots.  Usage: susun.py <folder-with-screenshots>
The folder holds the pictures made by android/uji/potret.py, as .png/.jpg or .webp."""
import io, pathlib, re, sys
from PIL import Image
from playwright.sync_api import sync_playwright
here = pathlib.Path(__file__).parent.resolve(); src = pathlib.Path(sys.argv[1]).resolve()
html = (here / "susun.html").read_text().replace("ASLI", (here / "../../android/uji/demo/komik-hujan.png").resolve().as_uri())
berkas = lambda n: next(f for e in (".webp", ".png", ".jpg") if (f := src / (n + e)).exists()).as_uri()
page = src / "_susun.html"; page.write_text(re.sub(r"IN/([\w-]+)\.webp", lambda m: berkas(m[1]), html))
with sync_playwright() as p:
    b = p.chromium.launch(); g = b.new_page(viewport={"width": 1700, "height": 1000}); g.goto(page.as_uri()); g.wait_for_timeout(1200)
    for n in re.findall(r'<div (?:class="[\w ]+" )?id="([\w-]+)"', html):
        im = Image.open(io.BytesIO(g.locator(f"#{n}").screenshot(omit_background=True)))
        im.save(here / f"{n}.webp", quality=88, method=6); print(n, im.size, (here / f"{n}.webp").stat().st_size // 1024, "KB")
    b.close()
page.unlink()
