"""ColorHex parsing, canonical formatting, and WCAG contrast ratio.

Pure standard library — no third-party dependencies. The theme sources emit
colour literals in four forms, all handled here:

    #RGB, #RRGGBB, #RRGGBBAA, rgba(r,g,b,a)

Everything the curation pipeline emits is a canonical lowercase
``#rrggbb`` / ``#rrggbbaa`` string, so byte-identical regeneration is possible.
"""

import re
import colorsys

__all__ = [
    "parse_color",
    "format_color",
    "normalize_color",
    "normalize_compound_color",
    "shift_lightness",
    "relative_luminance",
    "contrast_ratio",
    "contrast_hex",
]

_RGBA_RE = re.compile(
    r"rgba\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*([0-9]*\.?[0-9]+)\s*\)",
    re.IGNORECASE,
)


def parse_color(value):
    """Parse a colour literal into an ``(r, g, b, a)`` tuple of ints (0..255).

    Accepts ``#RGB``, ``#RGBA``, ``#RRGGBB``, ``#RRGGBBAA``, and
    ``rgba(r, g, b, a)`` where ``a`` is a float in ``0..1`` (CSS convention,
    which is what the marketplace uses) — an ``a`` above 1 is treated as a
    ``0..255`` byte. Raises ``ValueError`` on anything else.
    """
    if not isinstance(value, str):
        raise TypeError("colour must be a string, got %r" % type(value).__name__)
    s = value.strip()
    if s.startswith("#"):
        h = s[1:]
        n = len(h)
        if n == 3:
            return (int(h[0] * 2, 16), int(h[1] * 2, 16), int(h[2] * 2, 16), 255)
        if n == 4:
            return (int(h[0] * 2, 16), int(h[1] * 2, 16), int(h[2] * 2, 16), int(h[3] * 2, 16))
        if n == 6:
            return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)
        if n == 8:
            return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), int(h[6:8], 16))
        raise ValueError("invalid hex colour %r" % value)
    m = _RGBA_RE.fullmatch(s)
    if m:
        r = int(m.group(1))
        g = int(m.group(2))
        b = int(m.group(3))
        af = float(m.group(4))
        a = int(round(af * 255)) if af <= 1.0 else int(round(af))
        return (r, g, b, max(0, min(255, a)))
    raise ValueError("unparseable colour %r" % value)


def format_color(rgba):
    """Format an ``(r, g, b, a)`` tuple as canonical lowercase hex.

    Alpha 255 collapses to ``#rrggbb``; any other alpha emits ``#rrggbbaa``.
    """
    r, g, b, a = rgba
    if a == 255:
        return "#%02x%02x%02x" % (r, g, b)
    return "#%02x%02x%02x%02x" % (r, g, b, a)


def normalize_color(value):
    """Parse then reformat a colour literal to its canonical hex form."""
    return format_color(parse_color(value))


def normalize_compound_color(value):
    """Normalize a Compound ``Color(0xAARRGGBB)`` literal (``#aarrggbb``) to canonical hex.

    The 8-digit convention is alpha-LAST everywhere in this pipeline: ``parse_color`` reads
    ``#rrggbbaa`` and ``format_color`` emits ``#rrggbbaa``. Compound's generated token sources
    spell 8-digit colours alpha-FIRST (``Color(0xAARRGGBB)``). The one remaining alpha-first
    input is the stoa identity ramp in palette.json (``stoaIdentityRamp``); this adapter bridges
    it so the emitted bundle and the Kotlin parser agree. Non-8-digit input is already canonical
    and passes through ``normalize_color`` unchanged.
    """
    s = value.strip().lstrip("#")
    if len(s) != 8:
        return normalize_color(value)
    a, rgb = s[0:2], s[2:8]
    return normalize_color("#" + rgb + a)


def _channel_linear(c):
    c = c / 255.0
    if c <= 0.04045:
        return c / 12.92
    return ((c + 0.055) / 1.055) ** 2.4


def relative_luminance(rgb):
    """WCAG 2.x relative luminance for an ``(r, g, b)`` tuple (0..255)."""
    r, g, b = rgb
    return (
        0.2126 * _channel_linear(r)
        + 0.7152 * _channel_linear(g)
        + 0.0722 * _channel_linear(b)
    )


def contrast_ratio(c1, c2):
    """Contrast ratio between two ``(r, g, b)`` tuples, per WCAG 2.x."""
    l1 = relative_luminance(c1)
    l2 = relative_luminance(c2)
    hi, lo = max(l1, l2), min(l1, l2)
    return (hi + 0.05) / (lo + 0.05)


def contrast_hex(h1, h2):
    """Contrast ratio between two colour literals (any parseable form)."""
    return contrast_ratio(parse_color(h1)[:3], parse_color(h2)[:3])


def shift_lightness(value, delta_l):
    """Shift a colour's HSL lightness by ``delta_l`` (in -1..1) and return canonical hex.

    Mirrors the mapper's ``shiftLightness`` (used to derive the accent ramp): the derived
    accent fields ``iconAccentTertiary`` / ``textBadgeAccent`` are lightness steps of the
    curated accent, gated at >= 3:1 against the canvas. Alpha is preserved.
    """
    r, g, b, a = parse_color(value)
    h, l, s = colorsys.rgb_to_hls(r / 255.0, g / 255.0, b / 255.0)
    l2 = max(0.0, min(1.0, l + delta_l))
    r2, g2, b2 = colorsys.hls_to_rgb(h, l2, s)
    return format_color((round(r2 * 255), round(g2 * 255), round(b2 * 255), a))
