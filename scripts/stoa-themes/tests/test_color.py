"""Parser + contrast unit tests (unittest-style; also runnable under pytest)."""

import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from color import (  # noqa: E402
    contrast_hex,
    format_color,
    normalize_color,
    parse_color,
)


class TestColorParser(unittest.TestCase):
    def test_rgb_shorthand(self):
        self.assertEqual(parse_color("#f00"), (255, 0, 0, 255))
        self.assertEqual(parse_color("#0af"), (0, 170, 255, 255))

    def test_rrggbb(self):
        self.assertEqual(parse_color("#ff0000"), (255, 0, 0, 255))
        self.assertEqual(parse_color("#0d1117"), (13, 17, 23, 255))

    def test_rrggbbaa(self):
        self.assertEqual(parse_color("#ff000080"), (255, 0, 0, 128))
        self.assertEqual(parse_color("#1c00b85c"), (28, 0, 184, 92))

    def test_rgba(self):
        self.assertEqual(parse_color("rgba(255, 0, 0, 0.5)"), (255, 0, 0, 128))
        self.assertEqual(parse_color("rgba(97, 175, 239, 0.2)"), (97, 175, 239, 51))
        self.assertEqual(parse_color("rgba(62, 68, 81, 0.6)"), (62, 68, 81, 153))

    def test_normalize_is_canonical_lowercase(self):
        self.assertEqual(normalize_color("#f00"), "#ff0000")
        self.assertEqual(normalize_color("#ff000080"), "#ff000080")
        self.assertEqual(normalize_color("rgba(97,175,239,0.2)"), "#61afef33")
        self.assertEqual(normalize_color("#1c00b85c"), "#1c00b85c")

    def test_alpha_round_trip(self):
        # The stoa identity pin carries 8-digit alpha hexes; they must survive
        # parse -> format unchanged (spec B3 / palette doc section 5).
        for h in ("#1c00b85c", "#ff002412", "#00000000", "#6904b96a", "#3b07b661"):
            self.assertEqual(format_color(parse_color(h)), h)

    def test_invalid(self):
        for bad in ("#12", "#12345", "red", "rgb(1,2,3)", "", "#gggggg"):
            with self.assertRaises(ValueError):
                parse_color(bad)


class TestContrast(unittest.TestCase):
    def test_known_ratio(self):
        # White on black is 21:1, the WCAG maximum.
        self.assertAlmostEqual(contrast_hex("#ffffff", "#000000"), 21.0, places=1)
        # Identical colours are 1:1.
        self.assertAlmostEqual(contrast_hex("#2f81f7", "#2f81f7"), 1.0, places=3)

    def test_github_on_primary_under_aa(self):
        # Marketplace ships #ffffff on #2f81f7 (sub-AA); black clears 4.5.
        self.assertLess(contrast_hex("#ffffff", "#2f81f7"), 4.5)
        self.assertGreaterEqual(contrast_hex("#010409", "#2f81f7"), 4.5)


if __name__ == "__main__":
    unittest.main()
