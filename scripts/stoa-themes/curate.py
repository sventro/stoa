"""Stoa theme curation pipeline — Round B, Phase 0.

Fetches and archives the pinned theme sources, reads Polykleitos's palette
decisions from ``palette.json``, and emits the four Stoa runtime bundles plus
``THEME_LICENSES.md`` into the appearance library's assets tree.

The pipeline is deterministic: identical inputs (palette.json + the archived
sources) produce byte-identical outputs. No timestamps in the bundle body,
sorted JSON keys, canonical lowercase hex colour literals.

Subcommands
-----------
    python curate.py fetch    download + archive the pinned sources (network)
    python curate.py build    emit bundles + THEME_LICENSES.md (offline)
    python curate.py check    run the B6 contrast gates over the built bundles

``build`` and ``check`` never touch the network: they read the archived copies
under ``sources/`` and the checked-in ``palette.json``.
"""

import argparse
import hashlib
import json
import sys
import urllib.request
from pathlib import Path

from color import contrast_hex, normalize_color, normalize_compound_color, shift_lightness

HERE = Path(__file__).resolve().parent
REPO_ROOT = HERE.parent.parent
SOURCES_DIR = HERE / "sources"
PALETTE_PATH = HERE / "palette.json"
ASSETS_DIR = REPO_ROOT / "libraries/appearance/impl/src/main/assets/stoa/themes"
LICENSES_PATH = REPO_ROOT / "libraries/appearance/impl/src/main/assets/stoa/THEME_LICENSES.md"

LAUNCH_IDS = ["stoa", "github-dark-colorblind", "catppuccin-mocha", "one-dark-pro"]

# SurfacePalette fields, in the order of spec B3.
SURFACE_FIELDS = [
    "background", "foreground", "card", "popover", "secondary", "muted",
    "mutedForeground", "primary", "primaryForeground", "destructive",
    "destructiveForeground", "warning", "warningForeground", "border", "ring",
]

ACCENT_SOURCES = ("accent", "primary", "sidebarPrimary", "cursor")

# --- Pinned sources ----------------------------------------------------------

SOURCES = [
    # Dark halves — the Superset marketplace (no git commit; pinned by SHA-256).
    {
        "id": "github-dark-colorblind",
        "kind": "marketplace",
        "url": "https://superset.sh/marketplace/themes/github-dark-colorblind.json",
        "file": "github-dark-colorblind.json",
        "commit": None,
        "note": "Superset marketplace dark half",
    },
    {
        "id": "catppuccin-mocha",
        "kind": "marketplace",
        "url": "https://superset.sh/marketplace/themes/catppuccin-mocha.json",
        "file": "catppuccin-mocha.json",
        "commit": None,
        "note": "Superset marketplace dark half",
    },
    {
        "id": "one-dark-pro",
        "kind": "marketplace",
        "url": "https://superset.sh/marketplace/themes/one-dark-pro.json",
        "file": "one-dark-pro.json",
        "commit": None,
        "note": "Superset marketplace dark half",
    },
    # Light twins — upstream projects, pinned to exact commits.
    {
        "id": "github-light",
        "kind": "github",
        "repo": "primer/github-vscode-theme",
        "commit": "cd78e5e4e7bcf132a6f428ae0f32264bb1b729cf",
        "files": [
            {"src": "src/classic/colors.json", "dst": "primer-github-light-colors.json"},
            {"src": "src/classic/theme.js", "dst": "primer-theme.js"},
        ],
        "note": "GitHub Light (classic) colour scales + theme definition",
    },
    {
        "id": "catppuccin-latte",
        "kind": "github",
        "repo": "catppuccin/palette",
        "commit": "07d02aa110ef9eb7e7427afca5c73ba9cf7f8ebd",
        "tag": "v1.8.0",
        "files": [{"src": "palette.json", "dst": "catppuccin-palette.json"}],
        "note": "Catppuccin Latte flavour (palette.json v1.8.0)",
    },
    {
        "id": "one-light",
        "kind": "github",
        "repo": "atom/one-light-syntax",
        "commit": "d84579027410c576086dfca14d934c4bd74b0438",
        "files": [{"src": "styles/colors.less", "dst": "one-light-colors.less"}],
        "note": "One Light syntax colours (canvas + accent hues)",
    },
    {
        "id": "one-light-ui",
        "kind": "github",
        "repo": "atom/one-light-ui",
        "commit": "a27bce35088ecd323e44f5c2510bcf2d4e9efcf8",
        "files": [
            {"src": "styles/ui-variables-custom.less", "dst": "one-light-ui-custom.less"},
            {"src": "styles/ui-variables.less", "dst": "one-light-ui-variables.less"},
        ],
        "note": "One Light UI level colours (neutral surface derivation)",
    },
]


def _raw_url(repo, commit, src):
    return "https://raw.githubusercontent.com/%s/%s/%s" % (repo, commit, src)


def _download(url, dst):
    """Fetch a URL to ``dst`` with a browser-like User-Agent (the marketplace
    rejects the default urllib agent with HTTP 403)."""
    req = urllib.request.Request(url, headers={"User-Agent": "stoa-theme-curation/0.1"})
    with urllib.request.urlopen(req, timeout=30) as resp, open(dst, "wb") as out:
        out.write(resp.read())


def sha256_of(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def fetch_sources():
    """Download every pinned source and write the archive manifest."""
    SOURCES_DIR.mkdir(parents=True, exist_ok=True)
    manifest = []
    for s in SOURCES:
        entry = {k: s.get(k) for k in ("id", "kind", "repo", "commit", "tag", "url", "note")}
        entry["files"] = []
        if s["kind"] == "marketplace":
            dst = SOURCES_DIR / s["file"]
            _download(s["url"], dst)
            entry["files"].append({
                "src": s["url"],
                "dst": s["file"],
                "sha256": sha256_of(dst),
            })
        else:
            for f in s["files"]:
                dst = SOURCES_DIR / f["dst"]
                _download(_raw_url(s["repo"], s["commit"], f["src"]), dst)
                entry["files"].append({
                    "src": _raw_url(s["repo"], s["commit"], f["src"]),
                    "dst": f["dst"],
                    "sha256": sha256_of(dst),
                })
        manifest.append(entry)
    (SOURCES_DIR / "SOURCES.json").write_text(
        json.dumps(manifest, indent=2, sort_keys=True) + "\n", encoding="utf-8"
    )
    return manifest


def load_manifest():
    p = SOURCES_DIR / "SOURCES.json"
    if not p.exists():
        raise SystemExit("sources manifest missing — run `python curate.py fetch` first")
    return json.loads(p.read_text(encoding="utf-8"))


def load_marketplace(theme_id):
    return json.loads((SOURCES_DIR / ("%s.json" % theme_id)).read_text(encoding="utf-8"))


def load_palette():
    return json.loads(PALETTE_PATH.read_text(encoding="utf-8"))


def _theme(palette, theme_id):
    for t in palette["themes"]:
        if t["id"] == theme_id:
            return t
    raise KeyError("no palette theme %r" % theme_id)


def _swatch(theme, swatch_id):
    for s in theme["swatches"]:
        if s["id"] == swatch_id:
            return s
    raise KeyError("no swatch %r in theme %r" % (swatch_id, theme["id"]))


def _default_accent(theme, mode):
    return _swatch(theme, theme["defaultAccentSwatch"])[mode]["accent"]


def _on_primary_light(primary):
    """Pick an on-primary text that clears 4.5:1 in a light theme.

    White first; the only guaranteed-AA fallback for a mid-tone accent (e.g.
    One Light's #4078f2) is black — one of the two always passes for any
    non-extreme primary (WCAG: the two thresholds do not overlap).
    """
    if contrast_hex(primary, "#ffffff") >= 4.5:
        return "#ffffff"
    return "#000000"


def _on_primary_dark(primary, foreground, ui):
    """Return a dark-side on-primary text clearing 4.5:1, prefering source."""
    if contrast_hex(primary, foreground) >= 4.5:
        return foreground
    for c in (ui.get("tertiary"), ui.get("background")):
        if c and contrast_hex(primary, c) >= 4.5:
            return c
    return "#000000"


def _palette_link(theme, mode):
    """The curated per-mode link colour from palette.json, or None (mapper falls back to primary).

    Links are gated against the own-bubble background at >= 4.5:1 (F3), so the values here are
    hand-tuned per theme family to clear every swatch's message background in that mode.
    """
    v = (theme.get("link") or {}).get(mode)
    return normalize_color(v) if v else None


# --- Light-twin surface derivation ------------------------------------------

def _github_light(theme):
    """GitHub Light surfaces: palette anchors + Primer classic grey scale."""
    gray = json.loads((SOURCES_DIR / "primer-github-light-colors.json").read_text(encoding="utf-8"))["gray"]
    accent = _default_accent(theme, "light")
    surfaces = {
        "background": theme["canvas"]["light"],
        "foreground": theme["textPrimary"]["light"],
        "card": gray[0],
        "popover": gray[0],
        "secondary": gray[0],
        "muted": gray[1],
        "mutedForeground": gray[5],
        "primary": accent,
        "primaryForeground": _on_primary_light(accent),
        "destructive": _swatch(theme, "red")["light"]["accent"],
        "destructiveForeground": "#ffffff",
        "warning": _swatch(theme, "yellow")["light"]["accent"],
        "warningForeground": "#ffffff",
        "border": gray[2],
        "ring": accent,
    }
    meta = {
        "accentSource": "primary",
        "success": _swatch(theme, "green")["light"]["accent"],
        "info": accent,
        "link": _palette_link(theme, "light"),
    }
    return surfaces, meta


def _catppuccin_light(theme):
    """Catppuccin Latte surfaces: the latte flavour of palette.json v1.8.0."""
    latte = json.loads((SOURCES_DIR / "catppuccin-palette.json").read_text(encoding="utf-8"))
    colors = latte["latte"]["colors"]

    def c(name):
        return colors[name]["hex"]

    accent = c("mauve")
    surfaces = {
        "background": c("base"),
        "foreground": c("text"),
        "card": c("mantle"),
        "popover": c("mantle"),
        "secondary": c("surface0"),
        "muted": c("surface1"),
        "mutedForeground": c("subtext0"),
        "primary": accent,
        "primaryForeground": _on_primary_light(accent),
        "destructive": c("red"),
        "destructiveForeground": c("base"),
        "warning": c("yellow"),
        "warningForeground": c("base"),
        "border": c("surface0"),
        "ring": c("lavender"),
    }
    meta = {
        "accentSource": "primary",
        "success": c("green"),
        "info": c("blue"),
        "link": _palette_link(theme, "light"),
    }
    return surfaces, meta


def _one_light(theme):
    """One Light surfaces: palette anchors + one-light-ui level-colour ramp.

    One Light is a syntax theme; its UI sibling (atom/one-light-ui) derives the
    neutral surface ramp from the canvas via lighten/darken of level colours.
    We reproduce that ramp here deterministically:

        level-1 = lighten(canvas, 4%)  -> #ffffff  (input / card)
        level-2 = canvas               -> #fafafa
        level-3 = darken(canvas, 6%)   -> #ebebeb  (panels / muted)
        border  = darken(level-3, 6%)  -> #dedede
    """
    accent = _default_accent(theme, "light")
    mono2 = "#696c77"  # @mono-2: hsl(230, 6%, 44%) from one-light-syntax colors.less
    surfaces = {
        "background": theme["canvas"]["light"],
        "foreground": theme["textPrimary"]["light"],
        "card": "#ffffff",
        "popover": "#ffffff",
        "secondary": "#ebebeb",
        "muted": "#ebebeb",
        "mutedForeground": mono2,
        "primary": accent,
        "primaryForeground": _on_primary_light(accent),
        "destructive": _swatch(theme, "red")["light"]["accent"],
        "destructiveForeground": "#ffffff",
        "warning": _swatch(theme, "yellow")["light"]["accent"],
        "warningForeground": "#ffffff",
        "border": "#dedede",
        "ring": accent,
    }
    meta = {
        "accentSource": "primary",
        "success": _swatch(theme, "green")["light"]["accent"],
        "info": accent,
        "link": _palette_link(theme, "light"),
    }
    return surfaces, meta


LIGHT_DERIVERS = {
    "github-dark-colorblind": _github_light,
    "catppuccin-mocha": _catppuccin_light,
    "one-dark-pro": _one_light,
}


def _dark_palette(mkt, theme):
    ui = mkt["ui"]
    term = mkt["terminal"]
    surfaces = {f: ui[f] for f in SURFACE_FIELDS}
    surfaces["primaryForeground"] = _on_primary_dark(
        surfaces["primary"], surfaces["primaryForeground"], ui
    )
    meta = {
        "accentSource": "primary",
        "success": term["green"],
        "info": term["blue"],
        "link": _palette_link(theme, "dark"),
    }
    return surfaces, meta


def _mode_palette(surfaces, meta):
    return {
        "surfaces": {f: normalize_color(surfaces[f]) for f in SURFACE_FIELDS},
        "accentSource": meta["accentSource"],
        "success": normalize_color(meta["success"]) if meta["success"] else None,
        "info": normalize_color(meta["info"]) if meta["info"] else None,
        "link": meta["link"],
    }


def _swatch_side(side):
    if side is None:
        return None
    s = {"accent": normalize_color(side["accent"]) if side["accent"] else None}
    if side.get("message"):
        s["message"] = {
            "bg": normalize_color(side["message"]["bg"]),
            "fg": normalize_color(side["message"]["fg"]),
        }
    return s


def _build_swatches(theme, ramp=None):
    out = []
    for sw in theme["swatches"]:
        entry = {"id": sw["id"], "name": sw["name"]}
        for mode in ("light", "dark"):
            side = _swatch_side(sw.get(mode))
            if side is not None and ramp is not None and sw["id"] == "green":
                # The identity ramp hexes are Compound's `Color(0xAARRGGBB)` form; convert to the
                # pipeline's canonical `#rrggbbaa` so the Kotlin parser reads them correctly (F6).
                side["rampOverrides"] = {k: normalize_compound_color(v["hex"]) for k, v in ramp[mode].items()}
            entry[mode] = side
        out.append(entry)
    return out


def _provenance(theme, manifest):
    by_id = {m["id"]: m for m in manifest}
    prov = {}
    for mode, key in (("light", "light"), ("dark", "dark")):
        src = theme["provenance"][key] if "provenance" in theme else None
        prov[mode] = {"url": src, "commit": None, "sha256": None}
    return prov


def build_bundle(theme, palette, manifest):
    tid = theme["id"]
    if tid == "stoa":
        return {
            "id": "stoa",
            "name": "Stoa",
            "author": "Element",
            "license": None,
            "sourceUrl": None,
            "modeAvailability": "dual",
            "light": None,
            "dark": None,
            "swatches": _build_swatches(theme, palette["stoaIdentityRamp"]),
            "defaultAccentSwatch": theme["defaultAccentSwatch"],
            "defaultMessageSwatch": theme["defaultMessageSwatch"],
        }

    mkt = load_marketplace(tid)
    dark_surfaces, dark_meta = _dark_palette(mkt, theme)
    light_surfaces, light_meta = LIGHT_DERIVERS[tid](theme)

    return {
        "id": tid,
        "name": mkt["name"],
        "author": mkt["author"],
        "license": "MIT",
        "sourceUrl": "https://superset.sh/marketplace/themes/%s.json" % tid,
        "modeAvailability": "dual",
        "light": _mode_palette(light_surfaces, light_meta),
        "dark": _mode_palette(dark_surfaces, dark_meta),
        "swatches": _build_swatches(theme),
        "defaultAccentSwatch": theme["defaultAccentSwatch"],
        "defaultMessageSwatch": theme["defaultMessageSwatch"],
    }


def build_all_bundles():
    palette = load_palette()
    manifest = load_manifest()
    bundles = {}
    for tid in LAUNCH_IDS:
        bundles[tid] = build_bundle(_theme(palette, tid), palette, manifest)
    return bundles


def dump_bundle(bundle):
    return json.dumps(bundle, indent=2, sort_keys=True, ensure_ascii=False) + "\n"


# --- Contrast gates (spec B6) -----------------------------------------------

def check_gates(bundle, theme):
    """Return a list of failure strings; empty means the bundle passes B6."""
    failures = []
    for mode in ("light", "dark"):
        offered = bundle.get(mode) is not None or bundle["id"] == "stoa"
        if not offered:
            continue
        canvas = theme["canvas"][mode]
        text_primary = theme["textPrimary"][mode]

        # accent >= 3:1 vs canvas
        for sw in theme["swatches"]:
            side = sw.get(mode)
            if not side or side.get("accent") is None:
                continue
            r = contrast_hex(side["accent"], canvas)
            if r < 3.0:
                failures.append("%s/%s/%s accent %.2f < 3.0 vs canvas" % (bundle["id"], mode, sw["id"], r))

        # (F2) derived accent ramp fields >= 3:1 vs canvas — the fields the app actually
        # draws with (unread dot / typing dot = iconAccentTertiary). Pinned rampOverrides win;
        # otherwise the field is a lightness step of the curated accent.
        for sw in bundle["swatches"]:
            side = sw.get(mode)
            if not side or side.get("accent") is None:
                continue
            ro = side.get("rampOverrides") or {}
            tertiary = ro.get("iconAccentTertiary") or shift_lightness(side["accent"], -0.08)
            badge = ro.get("textBadgeAccent") or shift_lightness(side["accent"], -0.20 if mode == "light" else 0.20)
            r = contrast_hex(tertiary, canvas)
            if r < 3.0:
                failures.append("%s/%s/%s iconAccentTertiary %.2f < 3.0 vs canvas" % (bundle["id"], mode, sw["id"], r))
            r2 = contrast_hex(badge, canvas)
            if r2 < 3.0:
                failures.append("%s/%s/%s textBadgeAccent %.2f < 3.0 vs canvas" % (bundle["id"], mode, sw["id"], r2))

        # message fg >= 4.5:1 vs message bg ; textPrimary >= 4.5:1 vs bg
        for sw in theme["swatches"]:
            side = sw.get(mode)
            if not side or not side.get("message"):
                continue
            msg = side["message"]
            r = contrast_hex(msg["fg"], msg["bg"])
            if r < 4.5:
                failures.append("%s/%s/%s message fg:bg %.2f < 4.5" % (bundle["id"], mode, sw["id"], r))
            r2 = contrast_hex(text_primary, msg["bg"])
            if r2 < 4.5:
                failures.append("%s/%s/%s textPrimary:msgBg %.2f < 4.5" % (bundle["id"], mode, sw["id"], r2))

        # textPrimary >= 4.5:1 vs background
        r = contrast_hex(text_primary, canvas)
        if r < 4.5:
            failures.append("%s/%s textPrimary:background %.2f < 4.5" % (bundle["id"], mode, r))

        # primaryForeground >= 4.5:1 vs primary ; link >= 4.5:1 vs message bg
        # (surfaces only; identity theme N/A — it keeps Compound's own link tokens).
        mp = bundle.get(mode)
        if mp and mp.get("surfaces"):
            sf = mp["surfaces"]
            r = contrast_hex(sf["primaryForeground"], sf["primary"])
            if r < 4.5:
                failures.append("%s/%s primaryForeground:primary %.2f < 4.5" % (bundle["id"], mode, r))
            link = mp.get("link") or sf["primary"]
            for sw in theme["swatches"]:
                side = sw.get(mode)
                if not side or not side.get("message"):
                    continue
                rl = contrast_hex(link, side["message"]["bg"])
                if rl < 4.5:
                    failures.append("%s/%s/%s link %.2f < 4.5 vs message bg" % (bundle["id"], mode, sw["id"], rl))
    return failures


# --- Schema validation -------------------------------------------------------

def validate_bundle(bundle):
    """Validate a bundle against the Stoa schema (B3). Returns error list."""
    errs = []
    for f in ("id", "name", "author"):
        if not isinstance(bundle.get(f), str):
            errs.append("field %r missing/not string" % f)
    if "license" not in bundle:
        errs.append("missing 'license'")
    if "sourceUrl" not in bundle:
        errs.append("missing 'sourceUrl'")
    if bundle.get("modeAvailability") not in ("dual", "dark", "light"):
        errs.append("bad modeAvailability %r" % bundle.get("modeAvailability"))
    for mode in ("light", "dark"):
        if mode not in bundle:
            errs.append("missing %r palette" % mode)
            continue
        mp = bundle[mode]
        if mp is None:
            continue
        if not isinstance(mp, dict):
            errs.append("%r not a dict" % mode)
            continue
        sf = mp.get("surfaces")
        if not isinstance(sf, dict):
            errs.append("%s.surfaces missing" % mode)
        else:
            for f in SURFACE_FIELDS:
                v = sf.get(f)
                if not isinstance(v, str):
                    errs.append("%s.surfaces.%s missing/not string" % (mode, f))
                else:
                    try:
                        normalize_color(v)
                    except ValueError:
                        errs.append("%s.surfaces.%s unparseable %r" % (mode, f, v))
        if mp.get("accentSource") not in ACCENT_SOURCES:
            errs.append("%s.accentSource invalid %r" % (mode, mp.get("accentSource")))
        for opt in ("success", "info"):
            v = mp.get(opt)
            if v is not None:
                try:
                    normalize_color(v)
                except ValueError:
                    errs.append("%s.%s unparseable %r" % (mode, opt, v))
    for sw in bundle.get("swatches", []):
        if not isinstance(sw.get("id"), str) or not isinstance(sw.get("name"), str):
            errs.append("swatch missing id/name")
        for mode in ("light", "dark"):
            side = sw.get(mode)
            if side is None:
                continue
            if "accent" not in side:
                errs.append("swatch %s.%s missing accent" % (sw.get("id"), mode))
            msg = side.get("message")
            if msg is not None:
                for k in ("bg", "fg"):
                    if not isinstance(msg.get(k), str):
                        errs.append("swatch %s.%s.message.%s missing" % (sw.get("id"), mode, k))
            ro = side.get("rampOverrides")
            if ro is not None:
                for k, v in ro.items():
                    if not isinstance(v, str):
                        errs.append("swatch %s rampOverrides.%s not string" % (sw.get("id"), k))
    if not isinstance(bundle.get("defaultAccentSwatch"), str):
        errs.append("missing defaultAccentSwatch")
    if not isinstance(bundle.get("defaultMessageSwatch"), str):
        errs.append("missing defaultMessageSwatch")
    return errs


# --- Licence document --------------------------------------------------------

def _theme_license_rows(bundles, manifest):
    rows = {
        "stoa": ("Element", "local — Compound v10.2.3 (identity mapping)", "n/a (in-app default)",
                 "none — identity mapping, bit-exact to compoundColors"),
        "github-dark-colorblind": ("GitHub (primer/github-vscode-theme)",
                                   "superset.sh marketplace + primer/github-vscode-theme", "MIT",
                                   "on-primary foreground re-paired to clear 4.5:1 (marketplace ships #ffffff on #2f81f7 = 3.75:1); light twin derived from Primer classic scale"),
        "catppuccin-mocha": ("Catppuccin", "superset.sh marketplace + catppuccin/palette v1.8.0", "MIT",
                             "none — surfaces carried verbatim"),
        "one-dark-pro": ("Atom", "superset.sh marketplace + atom/one-light-syntax", "MIT",
                         "light on-primary foreground re-paired (white on #4078f2 = 4.05:1); light surfaces derived from atom/one-light-ui level colours"),
    }
    return rows


def render_licenses(bundles, manifest):
    lines = []
    lines.append("# Stoa Theme Licences")
    lines.append("")
    lines.append(
        "Bundled themes ship offline at build time (amendments 4 and 5); the app "
        "never fetches a theme at runtime. The Superset marketplace "
        "(https://superset.sh/marketplace) states no licence position anywhere — "
        "its pages and JSON carry only the author. Each theme's upstream licence "
        "is verified against its own source and recorded below."
    )
    lines.append("")
    lines.append("| Theme | Author | Source | Upstream licence | Local modifications |")
    lines.append("|---|---|---|---|---|")
    rows = _theme_license_rows(bundles, manifest)
    for tid in LAUNCH_IDS:
        author, src, lic, mods = rows[tid]
        lines.append("| %s | %s | %s | %s | %s |" % (tid, author, src, lic, mods))
    lines.append("")
    lines.append(
        "Excluded by owner ruling: **Ember** (authored by Superset Inc.; terms not "
        "stated on the marketplace) and **Atlas** (individual author Baris Can "
        "Sayin; no stated licence). The launch set is four themes."
    )
    lines.append("")
    lines.append("## Source archive")
    lines.append("")
    lines.append("Every input is archived under `scripts/stoa-themes/sources/` with its "
                 "source URL, upstream commit, and SHA-256 recorded in `SOURCES.json`.")
    lines.append("")
    for s in manifest:
        ref = s.get("repo") or s.get("url")
        commit = s.get("commit") or "—"
        lines.append("- **%s** — %s (commit `%s`)" % (s["id"], ref, commit))
        for f in s.get("files", []):
            lines.append("  - `%s` sha256 `%s`" % (f["dst"], f["sha256"]))
    lines.append("")
    return "\n".join(lines) + "\n"


# --- CLI ---------------------------------------------------------------------

def main(argv):
    ap = argparse.ArgumentParser(description="Stoa theme curation pipeline")
    ap.add_argument("command", choices=["fetch", "build", "check"])
    args = ap.parse_args(argv)

    if args.command == "fetch":
        fetch_sources()
        print("fetched %d sources -> %s" % (len(SOURCES), SOURCES_DIR))
        return 0

    bundles = build_all_bundles()
    palette = load_palette()
    manifest = load_manifest()

    if args.command == "build":
        ASSETS_DIR.mkdir(parents=True, exist_ok=True)
        for tid, bundle in bundles.items():
            (ASSETS_DIR / ("%s.json" % tid)).write_text(dump_bundle(bundle), encoding="utf-8")
        LICENSES_PATH.write_text(render_licenses(bundles, manifest), encoding="utf-8")
        for tid, bundle in bundles.items():
            failures = check_gates(bundle, _theme(palette, tid))
            if failures:
                print("GATE FAILED for %s:" % tid)
                for f in failures:
                    print("  - " + f)
                return 1
        print("emitted %d bundles -> %s" % (len(bundles), ASSETS_DIR))
        return 0

    # check
    ok = True
    for tid, bundle in bundles.items():
        failures = check_gates(bundle, _theme(palette, tid))
        if failures:
            ok = False
            print("GATE FAILED for %s:" % tid)
            for f in failures:
                print("  - " + f)
        else:
            print("GATE PASS  %s" % tid)
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
