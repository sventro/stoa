"""Bundle schema round-trip, contrast-gate, and stoa-identity tests.

The fixtures are the *real* emitted assets under
``libraries/appearance/impl/src/main/assets/stoa/themes/`` — the same files the
runtime will parse in Phase 1 (spec B6: "fixtures = real assets").
"""

import json
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import curate  # noqa: E402
from color import format_color, normalize_compound_color, parse_color  # noqa: E402

REPO_ROOT = Path(__file__).resolve().parent.parent.parent.parent
ASSETS_DIR = REPO_ROOT / "libraries/appearance/impl/src/main/assets/stoa/themes"


def _palette():
    return curate.load_palette()


def _theme(palette, tid):
    return curate._theme(palette, tid)


class TestBundleRoundTrip(unittest.TestCase):
    def test_assets_exist(self):
        for tid in curate.LAUNCH_IDS:
            self.assertTrue((ASSETS_DIR / ("%s.json" % tid)).exists(), tid)

    def test_round_trip_schema_and_determinism(self):
        for tid in curate.LAUNCH_IDS:
            raw = (ASSETS_DIR / ("%s.json" % tid)).read_text(encoding="utf-8")
            bundle = json.loads(raw)
            errs = curate.validate_bundle(bundle)
            self.assertEqual(errs, [], "schema errors in %s" % tid)
            # Deterministic: re-serialising the parsed bundle reproduces the file
            # byte-for-byte (sorted keys, canonical hex, no timestamps).
            self.assertEqual(curate.dump_bundle(bundle), raw, "non-deterministic %s" % tid)

    def test_rebuild_matches_committed_assets(self):
        # build_all_bundles() is offline; its output must equal the committed files.
        bundles = curate.build_all_bundles()
        for tid, bundle in bundles.items():
            on_disk = (ASSETS_DIR / ("%s.json" % tid)).read_text(encoding="utf-8")
            self.assertEqual(curate.dump_bundle(bundle), on_disk, "drift in %s" % tid)


class TestContrastGates(unittest.TestCase):
    def test_all_bundles_pass_b6(self):
        bundles = curate.build_all_bundles()
        palette = _palette()
        for tid, bundle in bundles.items():
            failures = curate.check_gates(bundle, _theme(palette, tid))
            self.assertEqual(failures, [], "gate failures in %s:\n  " % tid + "\n  ".join(failures))


class TestStoaIdentity(unittest.TestCase):
    def test_identity_mapping_field_for_field(self):
        palette = _palette()
        bundles = curate.build_all_bundles()
        stoa = bundles["stoa"]
        pinned = palette["stoaIdentityRamp"]

        green = next(s for s in stoa["swatches"] if s["id"] == "green")
        for mode in ("light", "dark"):
            overrides = green[mode]["rampOverrides"]
            self.assertIsNotNone(overrides, "green swatch missing %s ramp" % mode)
            self.assertEqual(set(overrides), set(pinned[mode]),
                             "%s ramp field set differs from the pin" % mode)
            for field, entry in pinned[mode].items():
                self.assertEqual(overrides[field], normalize_compound_color(entry["hex"]),
                                 "%s.%s != pinned Compound value" % (mode, field))

    def test_stoa_is_identity_palette(self):
        bundles = curate.build_all_bundles()
        stoa = bundles["stoa"]
        self.assertIsNone(stoa["light"])
        self.assertIsNone(stoa["dark"])
        self.assertEqual(stoa["modeAvailability"], "dual")


def _iter_colours(node):
    if isinstance(node, str) and node.startswith("#"):
        yield node
    elif isinstance(node, dict):
        for v in node.values():
            yield from _iter_colours(v)
    elif isinstance(node, list):
        for v in node:
            yield from _iter_colours(v)


class TestColorRoundTrip(unittest.TestCase):
    def test_every_bundle_colour_round_trips(self):
        # F6: the single 8-digit convention (alpha-LAST #rrggbbaa) is enforced end to end —
        # every colour literal in every emitted bundle must be canonical, so parse -> format is
        # identity. This is what lets the Kotlin identity test cover all 22 accent fields.
        bundles = curate.build_all_bundles()
        for tid, bundle in bundles.items():
            for value in _iter_colours(bundle):
                self.assertEqual(format_color(parse_color(value)), value,
                                 "%s: %s does not round-trip" % (tid, value))


if __name__ == "__main__":
    unittest.main()
