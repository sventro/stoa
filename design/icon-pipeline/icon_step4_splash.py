"""Step 4: rebuild the Android 12+ splash mark from the owl master.

The splash geometry follows the Android splash spec the previous mark was built to: a 288dp
canvas, the 192dp icon box, a 128dp mark inset 80dp from the edge with a -3dp optical nudge in Y.
The art itself is the owner's SVG, not a redraw: the same path data as the launcher foreground,
scaled so the mark's height is 128dp and centred with that nudge.
"""
import io
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
SRC = f"{ROOT}/design/stoa-owl-full.svg"
OUT = f"{ROOT}/app/src/main/res/drawable/ic_splash_mark.xml"

# Android 12 splash: 288dp canvas, 192dp icon box, 128dp mark, -3dp optical nudge on Y.
CANVAS = 288.0
MARK = 128.0
NUDGE_Y = -3.0

svg = io.open(SRC, encoding="utf-8").read()
vb = re.search(r'viewBox="([^"]+)"', svg).group(1)
vw, vh = (float(x) for x in vb.split()[2:4])

# Art bounds, measured from the rendered master (fractions of the canvas).
BBOX = {"minX": 0.2227, "minY": 0.1602, "maxX": 0.7734, "maxY": 0.8555}
art_x0, art_x1 = BBOX["minX"] * vw, BBOX["maxX"] * vw
art_y0, art_y1 = BBOX["minY"] * vh, BBOX["maxY"] * vh
art_w, art_h = art_x1 - art_x0, art_y1 - art_y0
print(f"art {art_w:.2f} x {art_h:.2f} u inside {vw:.2f} x {vh:.2f}")

scale = MARK / art_h
art_cx = (art_x0 + art_x1) / 2
art_cy = (art_y0 + art_y1) / 2
tx = CANVAS / 2 - art_cx * scale
ty = CANVAS / 2 + NUDGE_Y - art_cy * scale
print(f"scale {scale:.6f}  translate ({tx:.4f}, {ty:.4f})  -> mark {art_h * scale:.2f}dp tall")

# Every painted element of the owl group except the background plate.
g1_open = svg.index(">", svg.rindex("<g", 0, svg.index('id="g1"'))) + 1
g1_close = svg.rindex("</g>")
inner = svg[g1_open:g1_close]

paths = []
for m in re.finditer(r"<path\b([^>]*?)/>", inner, re.S):
    attrs = m.group(1)
    d = re.search(r'\bd="([^"]+)"', attrs, re.S)
    style = re.search(r'style="([^"]*)"', attrs)
    ident = re.search(r'id="([^"]+)"', attrs)
    if not d:
        continue
    st = (style.group(1) if style else "")
    if "display:none" in st:
        continue
    evenodd = "evenodd" in st
    paths.append((ident.group(1) if ident else "?", d.group(1), evenodd))

print("paths:", [(i, "evenOdd" if e else "nonzero") for i, _, e in paths])
assert paths, "no paths found"

lines = [
    '<?xml version="1.0" encoding="utf-8"?>',
    "<!--",
    "  ~ Copyright (c) 2026 Element Creations Ltd.",
    "  ~",
    "  ~ SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.",
    "  ~ Please see LICENSE files in the repository root for full details.",
    "  -->",
    "<!--",
    "  Stoa brand splash mark: the owl, on the brand-green splash background (#09664D).",
    "  Android 12+ splash spec: 288dp canvas, 192dp icon box, 128dp mark inset 80dp from the",
    "  canvas edge, with the -3dp optical nudge on Y. The paths are design/stoa-owl-full.svg's",
    "  own geometry, scaled and centred here rather than redrawn; the background plate and",
    "  gradient are dropped because the splash supplies the colour.",
    "-->",
    '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
    f'    android:width="{CANVAS:g}dp"',
    f'    android:height="{CANVAS:g}dp"',
    f'    android:viewportWidth="{CANVAS:g}"',
    f'    android:viewportHeight="{CANVAS:g}">',
    "    <group",
    f'        android:scaleX="{scale:.6f}"',
    f'        android:scaleY="{scale:.6f}"',
    f'        android:translateX="{tx:.4f}"',
    f'        android:translateY="{ty:.4f}">',
]
for ident, d, evenodd in paths:
    fill_type = '\n            android:fillType="evenOdd"' if evenodd else ""
    lines += [
        "        <path",
        f'            android:pathData="{d}"',
        '            android:fillColor="#FFFFFFFF"' + fill_type + " />",
    ]
lines += ["    </group>", "</vector>", ""]
io.open(OUT, "w", encoding="utf-8", newline="\n").write("\n".join(lines))
print("wrote", OUT)
