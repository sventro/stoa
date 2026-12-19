"""Step 3: install the rendered PNGs into the appicon module as WebP buckets."""
import io
import os
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
PNG = f"{ROOT}/.council/layers/png"
RES = f"{ROOT}/appicon/element/src/main/res"

BUCKETS = [
    ("mdpi", 48, 108),
    ("hdpi", 72, 162),
    ("xhdpi", 96, 216),
    ("xxhdpi", 144, 324),
    ("xxxhdpi", 192, 432),
]


def circle_mask(im):
    """Round launcher icon: the same art, clipped to a circle with a clean edge."""
    size = im.size[0]
    mask = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size * 4 - 1, size * 4 - 1), fill=255)
    mask = mask.resize((size, size), Image.LANCZOS)
    out = im.convert("RGBA")
    out.putalpha(mask)
    return out


written = []
for density, legacy_px, adaptive_px in BUCKETS:
    d = f"{RES}/mipmap-{density}"
    os.makedirs(d, exist_ok=True)

    full = Image.open(f"{PNG}/full_{legacy_px}.png")
    full.convert("RGB").save(f"{d}/ic_launcher.webp", "WEBP", quality=95, method=6)
    circle_mask(full).save(f"{d}/ic_launcher_round.webp", "WEBP", quality=95, method=6)

    Image.open(f"{PNG}/background_{adaptive_px}.png").convert("RGB").save(
        f"{d}/ic_launcher_background.webp", "WEBP", quality=95, method=6)
    Image.open(f"{PNG}/foreground_{adaptive_px}.png").convert("RGBA").save(
        f"{d}/ic_launcher_foreground.webp", "WEBP", quality=95, method=6)
    Image.open(f"{PNG}/monochrome_{adaptive_px}.png").convert("RGBA").save(
        f"{d}/ic_launcher_monochrome.webp", "WEBP", quality=95, method=6)

    written.append(f"mipmap-{density}")

Image.open(f"{PNG}/full_512.png").convert("RGB").save(
    f"{ROOT}/appicon/element/src/main/ic_launcher-playstore.png", "PNG")

print("buckets written:", ", ".join(written))
for density, _, _ in BUCKETS:
    files = sorted(os.listdir(f"{RES}/mipmap-{density}"))
    print(f"  mipmap-{density}: {len(files)} files")

# Sanity: the art must sit inside the adaptive safe circle (0.333 radius of the 108 canvas).
for density, _, adaptive_px in BUCKETS:
    im = Image.open(f"{RES}/mipmap-{density}/ic_launcher_foreground.webp").convert("RGBA")
    w, h = im.size
    cx, cy = w / 2, h / 2
    alpha = im.getchannel("A")
    outside = 0
    far = 0.0
    px = alpha.load()
    for y in range(h):
        for x in range(w):
            if px[x, y] > 40:
                r = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5 / w
                far = max(far, r)
                if r > 0.3333:
                    outside += 1
    print(f"  {density:8s} fg opaque outside safe circle: {outside} px, max radius {far:.3f} of canvas")
