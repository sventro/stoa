# Stoa theme curation — Round B, Phase 0

Build-time curation pipeline that turns the pinned theme sources into the four
Stoa runtime bundles shipped in the appearance library's assets. No runtime
Kotlin code lives here — this is the offline, deterministic asset generator.

## What it produces

```
libraries/appearance/impl/src/main/assets/stoa/themes/
  stoa.json                    # default — identity mapping, bit-exact to Compound
  github-dark-colorblind.json  # GitHub Dark Colorblind + GitHub Light twin
  catppuccin-mocha.json        # Catppuccin Mocha + Latte twin
  one-dark-pro.json            # One Dark Pro + One Light twin
libraries/appearance/impl/src/main/assets/stoa/THEME_LICENSES.md
```

Each bundle is the **Stoa runtime schema** (spec B3) — not a copy of the
marketplace format. `stoa` has `light`/`dark` null (identity); the three dark
themes carry a `ModePalette` per mode plus the curated swatch list.

## Regenerate

```bash
# 1. Fetch + archive the pinned sources (network, one-off) — writes sources/SOURCES.json
python scripts/stoa-themes/curate.py fetch

# 2. Emit the bundles + THEME_LICENSES.md and run the B6 contrast gates
python scripts/stoa-themes/curate.py build

# 3. Run the unit tests
python -m unittest discover -s scripts/stoa-themes/tests -p "test_*.py" -v
```

`build` and the tests are **offline**: they read `palette.json` and the archived
files under `sources/`, never the network. Identical inputs produce
byte-identical outputs (sorted JSON keys, canonical lowercase hex, no
timestamps in the bundle body).

## What is pinned, and why

Every input is pinned so regeneration is reproducible and auditable:

| Input | Pin | Why |
|---|---|---|
| Dark halves (`github-dark-colorblind`, `catppuccin-mocha`, `one-dark-pro`) | `superset.sh/marketplace/themes/<id>.json`, SHA-256 recorded | the marketplace has no git history; the archived copy's hash is the pin |
| GitHub Light | `primer/github-vscode-theme` @ `cd78e5e…` (`src/classic/colors.json`, `theme.js`) | Primer's classic colour scales + theme definition |
| Catppuccin Latte | `catppuccin/palette` @ `07d02aa…` (tag `v1.8.0`, `palette.json`) | the official Latte flavour |
| One Light | `atom/one-light-syntax` @ `d845790…` (`styles/colors.less`) | the pinned syntax source (canvas + accent hues) |
| One Light UI (neutrals) | `atom/one-light-ui` @ `a27bce3…` (`styles/ui-variables*.less`) | One Light is a syntax theme; its UI sibling supplies the neutral surface ramp |
| Palette decisions | `palette.json` (extracted verbatim from `.council/round-b-palette.md`) | Polykleitos's curated swatches, canvas, text-primary, defaults, padlock, splash, and the stoa identity ramp |

All sources are archived under `sources/` with their URL, upstream commit, and
SHA-256 in `SOURCES.json`.

## The light twins

The marketplace ships only dark halves (the light twins 404 there — spec
correction 3). The light `ModePalette.surfaces` are derived at build time:

- **Catppuccin Latte** — mapped field-for-field from the `latte` flavour of
  `palette.json` (base→background, text→foreground, mantle→card, surface0/1→
  secondary/muted, subtext0→mutedForeground, mauve→primary, lavender→ring).
- **GitHub Light** — the pinned anchors (`#ffffff` canvas, `#1f2328` text, the
  swatch hues) come from the palette doc (new-Primer primitives); the neutral
  surface ramp (card/popover/muted/mutedForeground/border) is Primer's classic
  grey scale (`gray[0/1/2/5]`) from `src/classic/colors.json`.
- **One Light** — canvas/text-primary and the accent/message swatches are the
  palette doc's pinned values; the neutral ramp (`#ffffff` card,
  `#ebebeb` muted, `#dedede` border) reproduces `atom/one-light-ui`'s
  lighten/darken level-colour ramp off the `#fafafa` canvas.

The light `primary` is each theme's default accent swatch; `primaryForeground`
is chosen to clear 4.5:1 (white, or black where the accent is a mid-tone —
One Light's `#4078f2` hosts only black at AA).

## Contrast gates (spec B6)

The same checks run in the build and the tests, over the emitted assets:

- accent ≥ 3:1 vs canvas, per offered mode;
- message `fg` ≥ 4.5:1 vs message `bg`;
- `textPrimary` ≥ 4.5:1 vs both `background` and the default bubble `bg`;
- `primaryForeground` ≥ 4.5:1 vs `primary`.

A failure fails the build. The only place the sources needed adjustment was
`primaryForeground` (GitHub dark ships `#ffffff` on `#2f81f7` = 3.75:1;
One Light's white on `#4078f2` = 4.05:1) — both re-paired to a value that
clears 4.5:1, recorded in `THEME_LICENSES.md`.

## Licence position

The Superset marketplace states no licence position anywhere (its pages and
JSON carry only the author). Each theme's upstream licence is verified against
its own source and recorded in `THEME_LICENSES.md`: Catppuccin (MIT), GitHub
Primer (MIT), One Dark/One Light (MIT). **Ember** (Superset Inc., terms not
stated) and **Atlas** (Baris Can Sayin, individual author, no licence) are
**excluded by owner ruling** — the launch set is four themes.

## Layout

```
scripts/stoa-themes/
  curate.py      # fetch / build / check (stdlib only, no third-party deps)
  color.py       # ColorHex parser (#RGB/#RRGGBB/#RRGGBBAA/rgba) + WCAG contrast
  palette.json   # Polykleitos's palette decisions, verbatim from round-b-palette.md
  sources/       # archived raw inputs + SOURCES.json (URL + commit + SHA-256)
  tests/         # unittest (also runnable under pytest)
```
