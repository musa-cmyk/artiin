#!/usr/bin/env python3
"""Makes the sample files for the README pictures. All text and drawings are our own.
Usage: buat.py  (writes komik-hujan.png and The-Old-Lighthouse.docx next to this script; needs playwright and python-docx)"""
import pathlib
from docx import Document
from playwright.sync_api import sync_playwright
here = pathlib.Path(__file__).parent
with sync_playwright() as p:
    b = p.chromium.launch(); g = b.new_page(viewport={"width": 1200, "height": 1600})
    g.goto((here / "komik.html").as_uri()); g.wait_for_timeout(500); g.screenshot(path=here / "komik-hujan.png"); b.close()
d = Document(); d.core_properties.author = "Ruang Digital"
d.add_heading("The Old Lighthouse", 1)
for t in ("The old lighthouse stood on a small hill near the sea.",
          "Every evening, a girl climbed the stairs and lit the lamp.",
          "One night, a strong storm came. The fishermen could not see the beach.",
          "The girl stayed awake and kept the light on until morning.",
          "When the sun rose, all the boats came home safely.",
          "Since that night, the village has never forgotten the light on the hill."): d.add_paragraph(t)
d.save(here / "The-Old-Lighthouse.docx")
