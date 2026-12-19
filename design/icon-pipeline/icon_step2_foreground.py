"""Step 2: build the adaptive foreground and monochrome layers from the measured art bounds."""
import io
import json
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
OUT = f"{ROOT}/.council/layers"

manifest = json.load(io.open(f"{OUT}/manifest.json", encoding="utf-8"))
vw, vh = manifest["view"]
content = io.open(f"{OUT}/content.svg", encoding="utf-8").read()
body = re.search(r"<svg\b[^>]*>(.*)</svg>", content, re.S).group(1)

# Measured from the browser render at 256px: art bounds as fractions of the canvas.
BBOX = {"minX": 0.2227, "minY": 0.1602, "maxX": 0.7734, "maxY": 0.8555}
art_h = (BBOX["maxY"] - BBOX["minY"]) * vh
SAFE_ZONE = 72.0 / 108.0          # Android's adaptive-icon safe circle, 72dp inside 108dp
target = SAFE_ZONE * vh           # the art should fill the safe zone exactly, no more
scale = target / art_h
# The art is wider than it is tall, so the bbox-fit above still lets its corners poke past a
# circular launcher mask. The shipped icon's own standard (previous re-render) is that no
# opaque pixel exceeds radius 0.325 of the canvas; measure and correct to that.
TARGET_MAX_RADIUS = 0.325
measured_max_radius_at_bbox_fit = 0.404  # from the rendered foreground, all buckets agree
scale = scale * (TARGET_MAX_RADIUS / measured_max_radius_at_bbox_fit)
print(f"art height {art_h:.2f}u of {vh:.2f}u ({art_h/vh*100:.1f}%), safe zone {target:.2f}u, scale {scale:.4f}")

# Centre the art in the canvas, then scale about the centre.
art_cx = (BBOX["minX"] + BBOX["maxX"]) / 2 * vw
art_cy = (BBOX["minY"] + BBOX["maxY"]) / 2 * vh
cx, cy = vw / 2, vh / 2
dx, dy = cx - art_cx * scale + (art_cx - art_cx), cy - art_cy * scale
# transform: move art centre to canvas centre, with the scale applied
tx = cx - art_cx * scale
ty = cy - art_cy * scale
xf = f"translate({tx:.4f},{ty:.4f}) scale({scale:.6f})"
print("transform:", xf)

HEAD = (
    '<?xml version="1.0" encoding="UTF-8"?>\n'
    f'<svg xmlns="http://www.w3.org/2000/svg"'
    ' xmlns:inkscape="http://www.inkscape.org/namespaces/inkscape"'
    ' xmlns:sodipodi="http://sodipodi.sourceforge.net/DTD/sodipodi-0.dtd"'
    f' width="{vw}" height="{vh}" viewBox="0 0 {vw} {vh}" version="1.1">\n'
)

io.open(f"{OUT}/foreground.svg", "w", encoding="utf-8").write(
    HEAD + f'<g transform="{xf}">\n' + body + "\n</g>\n</svg>\n"
)

mono_body = re.sub(r"fill:#[0-9a-fA-F]{3,8}", "fill:#ffffff", body)
mono_body = re.sub(r"stroke:#[0-9a-fA-F]{3,8}", "stroke:none", mono_body)
io.open(f"{OUT}/monochrome.svg", "w", encoding="utf-8").write(
    HEAD + f'<g transform="{xf}">\n' + mono_body + "\n</g>\n</svg>\n"
)

import xml.etree.ElementTree as ET
for name in ("foreground", "monochrome"):
    ET.parse(f"{OUT}/{name}.svg")
    print(f"  {name:11s} {os.path.getsize(f'{OUT}/{name}.svg'):7d} bytes, parses OK")
