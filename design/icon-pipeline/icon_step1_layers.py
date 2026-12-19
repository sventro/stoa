"""Step 1 of the Stoa icon pipeline: split the master into renderable layers.

Nothing is redrawn. Every layer is the owner's own geometry, re-scoped:
  background.svg  the gradient plate only
  content.svg     the owl, column and body on transparency (used to measure the art's bounds)
  full.svg        the master as authored (legacy launcher + Play Store)
and ic_notification.xml is built from the status-bar SVG's paths + its own group matrix.
"""
import io
import json
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
FULL = f"{ROOT}/.council/new-icon.svg"
BAR = f"{ROOT}/.council/status-bar-logo.svg"
OUT = f"{ROOT}/.council/layers"
os.makedirs(OUT, exist_ok=True)

full = io.open(FULL, encoding="utf-8").read()
vb = re.search(r'viewBox="([^"]+)"', full).group(1)
vw, vh = (float(x) for x in vb.split()[2:4])

defs = re.search(r"<defs\b.*?</defs>", full, re.S)
assert defs, "no defs block"
defs = defs.group(0)

# Elements of the StoaOwl group, in document order.
g1_start = full.rindex("<g", 0, full.index('id="g1"'))
g1_open_end = full.index(">", g1_start) + 1
g1_close = full.rindex("</g>")
inner = full[g1_open_end:g1_close]

elements = []
for m in re.finditer(r"<(rect|path)\b([^>]*?)/>", inner, re.S):
    tag, attrs = m.group(1), m.group(2)
    idm = re.search(r'id="([^"]+)"', attrs)
    lac = re.search(r'inkscape:label="([^"]+)"', attrs)
    dm = re.search(r'\bd="([^"]+)"', attrs, re.S)
    elements.append({
        "tag": tag,
        "id": idm.group(1) if idm else None,
        "label": lac.group(1) if lac else None,
        "xml": m.group(0),
        "d": dm.group(1) if dm else None,
    })

print("elements in group:", [(e["tag"], e["id"], e["label"]) for e in elements])

background = next(e for e in elements if e["id"] == "background")
art = [e for e in elements if e["id"] != "background"]

HEAD = (
    '<?xml version="1.0" encoding="UTF-8"?>\n'
    f'<svg xmlns="http://www.w3.org/2000/svg" xmlns:inkscape="http://www.inkscape.org/namespaces/inkscape" xmlns:sodipodi="http://sodipodi.sourceforge.net/DTD/sodipodi-0.dtd" xmlns:xlink="http://www.w3.org/1999/xlink" width="{vw}" height="{vh}" viewBox="{vb}" version="1.1">\n'
)

io.open(f"{OUT}/background.svg", "w", encoding="utf-8").write(
    HEAD + defs + "\n" + background["xml"] + "\n</svg>\n"
)
io.open(f"{OUT}/content.svg", "w", encoding="utf-8").write(
    HEAD + "\n".join(e["xml"] for e in art) + "\n</svg>\n"
)
io.open(f"{OUT}/full.svg", "w", encoding="utf-8").write(full)

# Geometry manifest for the later steps.
io.open(f"{OUT}/manifest.json", "w", encoding="utf-8").write(json.dumps({
    "viewBox": vb,
    "view": [vw, vh],
    "artIds": [e["id"] for e in art],
    "artCount": len(art),
}, indent=2))

# --- the status-bar drawable -----------------------------------------------
bar = io.open(BAR, encoding="utf-8").read()
bar_vb = re.search(r'viewBox="([^"]+)"', bar).group(1)
bar_w, bar_h = (float(x) for x in bar_vb.split()[2:4])
a, b, c, d, e, f = (float(v) for v in
                    re.search(r'transform="matrix\(([^)]+)\)"', bar).group(1).split(","))


def path_by_id(src, ident):
    for m in re.finditer(r"<path\b([^>]*?)/>", src, re.S):
        attrs = m.group(1)
        if re.search(r'\bid="%s"' % re.escape(ident), attrs):
            dm = re.search(r'\bd="([^"]+)"', attrs, re.S)
            return dm.group(1) if dm else None
    return None


head_d = path_by_id(bar, "path12")   # Owl_Head
disc_d = path_by_id(bar, "path1")    # facial disc + eye cut-outs
assert head_d and disc_d, (len(head_d or ""), len(disc_d or ""))

lines = [
    '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
    '    android:width="24dp"',
    '    android:height="24dp"',
    f'    android:viewportWidth="{bar_w}"',
    f'    android:viewportHeight="{bar_h}">',
    "    <!-- Stoa status-bar mark: the owl head and facial disc from the owner's status-bar SVG,",
    "         traced from that file's own path data and group matrix rather than redrawn. Owl_Body",
    "         is display:none in the source and stays out: at 24dp the head alone already covers",
    "         52.8% of the tile, and the body pushes the glyph toward a solid blob.",
    "         The system keeps only the alpha channel and tints it, so there is one flat colour. -->",
    "    <group",
    f'        android:translateX="{e}"',
    f'        android:translateY="{f}"',
    f'        android:scaleX="{a}"',
    f'        android:scaleY="{d}">',
    "        <path",
    '            android:fillColor="#FFFFFFFF"',
    f'            android:pathData="{head_d}" />',
    "        <path",
    '            android:fillColor="#FFFFFFFF"',
    f'            android:pathData="{disc_d}" />',
    "    </group>",
    "</vector>",
    "",
]
drawable = f"{ROOT}/libraries/designsystem/src/main/res/drawable/ic_notification.xml"
io.open(drawable, "w", encoding="utf-8", newline="\n").write("\n".join(lines))

for name in ("background", "content", "full"):
    p = f"{OUT}/{name}.svg"
    print(f"  {name:11s} {os.path.getsize(p):7d} bytes")
print("wrote", drawable)
