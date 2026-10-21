# Round B — Palette curation (issue #10)

Status: **CURATION — Polykleitos sign-off.** Branch `stoa`, Round B Phase 0 input.
Author: Polykleitos. 2026-10-21. Consumers: `scripts/stoa-themes/` (this document's JSON
block is the machine input), Architekton (Phase 2–3), owner (padlock + splash rulings).

Launch set: **stoa (default), github-dark-colorblind, catppuccin-mocha, one-dark-pro.**
Ember and Atlas dropped (licence). All four themes are **dual-mode**: the three dark
themes ship with their official light twins, stoa is dual by inheritance.

---

## 0. Corrections to the brief

Three things in the brief do not survive contact with the source files. Corrected here,
because the palette depends on all three.

**0.1 — The logo master does not contain the brief's green.** The brief asks me to confirm
`#224d43` "against the logo master `design/stoa-logo-final.svg` (cream `#ece7df`, gradient
`#4b9665 → #224d43`)". The master's gradient is not that pair. It is:

| Element | Master value |
|---|---|
| `linearGradient3409` stop 0 | `#39c76d` |
| `linearGradient3409` stop 1 (opacity 0.98) | `#09664d` |
| Roof / lintel / both pillars / speech bubble | `#f6f3ef` |
| Both discs (`ellipse01`, `ellipse02`) | `#ece7df` |

So `#224d43` appears nowhere in the master, and the cream the mark is built from is
`#f6f3ef` — `#ece7df` is only the two discs. The `sodipodi:docname` is
`stoaLogo_moreSaturated.svg`: the brief quotes an earlier, desaturated revision. Section 8
resolves the splash against the file that actually exists.

**0.2 — Light-mode message bubbles cannot be dark.** Spec B6 requires `textPrimary` to pass
4.5:1 against `messageFromMeBackground`. In a light theme `textPrimary` is dark
(`#1f2328`, `#4c4f69`, `#383a42`), so the bubble background must be a *light* surface —
there is no mid-tone or dark bubble that can pass, in any of the three light twins. The
"solid bubble with white text" idiom is therefore not buildable under the current gate set.
Every light-mode pair below is a pale wash with dark ink on it, and that is the gate forcing
the design, not a taste preference. Recorded so nobody re-litigates it in Phase 2.

**0.3 — Catppuccin Latte cannot carry three of its own accents.** Latte's green, yellow and
pink land at 2.96, 2.31 and 2.34 against `#eff1f5` — under the 3:1 gate. Latte's accent
hues are tuned for syntax highlighting and large fills, not for a 16dp icon on base. Those
three swatches are offered **dark-side only** (Section 3.3). This is the "offer fewer swatches
rather than forcing one" branch, exercised three times.

---

## 1. The canon for this round

Every colour in this document obeys five rules. They are stated so the curation script and
any later reviewer can audit a value rather than argue about it.

1. **Hue provenance.** `accent` is a hue published by the theme's own project — the
   marketplace `terminal` ANSI-16 block, its `ui.primary`, or the upstream palette file.
   No hue is invented.
2. **Two curated values, not a tint.** `message.bg` and `message.fg` are separate
   hand-chosen steps of the accent's hue — never `alpha(accent, n)` over the canvas. Both
   are lightness/chroma moves on an existing hue; neither introduces a new one.
3. **The dark bubble band.** `bg` sits one surface step above the canvas (relative luminance
   ≈ 1.5–4× canvas L), hue-warmed. `fg` is the family's *bright* step. The bubble reads as a
   tinted plane lifted off the canvas, exactly as Compound's own `#323539` bubble sits above
   `#101317`.
4. **The light bubble band.** `bg` is a pale hue wash (L ≈ 0.85–0.93). `fg` is a deep ink
   step of the same hue (L ≈ 0.10–0.15). Pale wash + deep ink is the only pairing that can
   satisfy both gates in light mode (see 0.2).
5. **Three gates, measured, per side.** `accent` vs `bgCanvasDefault` ≥ 3:1.
   `message.fg` vs `message.bg` ≥ 4.5:1. `textPrimary` vs `message.bg` ≥ 4.5:1.

**Which gate actually binds depends on the mode.** In dark mode `textPrimary` is light and
the *fg/bg* gate binds — that is why One Dark's bubbles sit deeper than the other themes: its
`#abb2bf` foreground is dim (L 0.444), so a bright-hue fg forces the bg further down. In
light mode the pale wash makes fg/bg the easy gate and `textPrimary`/bg the one with less
headroom. Stating which gate binds per theme is how you tell whether a swatch is comfortably
placed or scraping in.

**Swatch count is the family's distinct hues.** Neutrals (`black`, `white`, `brightBlack`,
`brightWhite`) are not accents. Bright variants that repeat a hue are not a second swatch —
One Dark's `brightRed` *is* `red`; Catppuccin's `brightGreen` *is* `green`. Counts below are
what survived both filters and the gates: stoa 5, GitHub 6, Catppuccin 7, One Dark 6.

---

## 2. Sources

| Theme | Dark half | Light half |
|---|---|---|
| stoa | Compound v10.2.3, local tokens (identity) | same |
| github-dark-colorblind | `superset.sh/marketplace/themes/github-dark-colorblind.json` | primer/github-vscode-theme, `github-light-default` (ansi16 + tokenColors) |
| catppuccin-mocha | `…/catppuccin-mocha.json` | `catppuccin/palette` `palette.json` v1.8.0, flavour `latte` |
| one-dark-pro | `…/one-dark-pro.json` | `atom/one-light-syntax`, `styles/colors.less` |

All fetched 2026-10-21. The marketplace carries dark halves only — the light twins 404 there,
confirming spec correction 3. Light halves come from each upstream's own published palette;
nothing is fetched at runtime.

Two source notes worth carrying into `THEME_LICENSES.md`:

- The GitHub bundle's `name` is `GitHub Dark Colorblind` while its own `description` reads
  `GitHub Dark Default theme for Superset`, and its ANSI values are GitHub Dark Default's. The
  source does not claim a colourblind-tuned palette, so the swatches are Primer's and
  legitimate — but `THEME_LICENSES.md` should not assert colourblind separation the file
  itself never asserts.
- One Light's canvas is derived, not quoted: `colors.less` sets `@syntax-brightness: 98%` and
  `@syntax-saturation: 1%` at hue 230, which resolves to `#fafafa`. That is the value used.

---

## 3. Swatch lists and measured ratios

Format per row: **accent** (dark value shown for dark rows) — `accent` vs canvas |
`message.bg` / `message.fg` — fg:bg | textPrimary:bg.

### 3.1 stoa — `default` + a four-member green family (5 entries)

Identity mapping preserved. Canvas `#ffffff` / `#101317`, textPrimary `#1b1d22` / `#ebeef2`.

Four measured gates per side, plus the derived-`iconAccentTertiary` margin, because the
remediation round extends the gate to ramp-derived fields (F2) as well as to links (F3). Two
columns are new in this table (`link:bg`, `tert:canvas`); the other three themes' tables are
unchanged, and their link values are the remediation round's to supply.

| Swatch | Mode | Accent | Acc:canvas | msg bg | msg fg | fg:bg | tp:bg | link | link:bg | tert:canvas |
|---|---|---|---|---|---|---|---|---|---|---|
| default | light | — (no override) | — | `#e1e6ec` | `#1b1d22` | 13.43 | 13.43 | `#064ab1` ‡ | 6.38 ‡ | — ‡ |
| default | dark | — (no override) | — | `#323539` | `#ebeef2` | 10.59 | 10.59 | `#7aacf4` ‡ | 5.30 ‡ | — ‡ |
| green | light | `#007a61` | 5.31 | `#86e5c8` | `#101317` | 12.47 | 11.29 | `#005846` | 5.66 | 3.20 |
| green | dark | `#129a78` | 5.25 | `#004332` | `#ffffff` | 11.36 | 9.76 | `#6ddfba` | 6.98 | 3.30 |
| fern | light | `#00804f` | 5.00 | `#6fecaa` | `#101317` | 12.64 | 11.45 | `#005a36` | 5.67 | 3.05 |
| fern | dark | `#22b977` | 7.34 | `#004025` | `#ffffff` | 11.93 | 10.25 | `#56de9a` | 6.99 | 5.01 |
| sage | light | `#5b7a6c` | 4.72 | `#c1e2d2` | `#101317` | 13.37 | 12.11 | `#3e584c` | 5.57 | 3.50 |
| sage | dark | `#749385` | 5.55 | `#293932` | `#ffffff` | 12.17 | 10.46 | `#abccbc` | 7.01 | 4.15 |
| forest | light | `#236438` | 7.12 | `#acebba` | `#101317` | 13.61 | 12.32 | `#295d38` | 5.65 | 4.77 |
| forest | dark | `#4e8e5f` | 4.75 | `#193b23` | `#ffffff` | 12.42 | 10.67 | `#8fd19f` | 6.97 | 3.39 |

‡ inherited from Compound, not curated — see "the identity link" below.

**Nothing that ships today moves.** `default` is still the synthetic no-override entry: its
pairs are today's `messageFromMeBackground` + `textPrimary`, byte-for-byte. `green` is still
`colorGreen900` per mode (`#007a61` / `#129a78`) over the same Compound wash (`colorGreen400`
light, `#004332` dark) with the same ink, and it is still the only swatch that carries
`rampOverrides`. An install that never opens the picker resolves exactly what it resolved at
`7b745efe72`.

#### 3.1.1 The family, and why each member exists

**The hue axis is the mark's own gradient, sampled at four stations.** `linearGradient3409` in
`design/stoa-logo-final.svg` runs `#39c76d` → `#09664d`; in OKLCH that is 151.2° → 168.1°. The
family's measured hues in light mode are forest 151.1, fern 158.1, sage 165.4, green 171.9.
Three members are points on that gradient; `green` is Compound's own step, 3.8° past the
gradient's blue stop. No member introduces a hue the mark does not already own. That is the
constraint that keeps the family from reading as a different theme wearing Stoa's layout.

**Chroma is the second axis, because lightness is not free.** The 3:1 floor against `#ffffff`
caps every light accent below `Y` 0.30, so all four land between L 0.450 and 0.551 — a 0.10
span. Distinction has to come from hue and saturation, so chroma alternates: sage 0.042,
forest 0.097, green 0.100, fern 0.123. That is a 2.9× spread in light and 3.8× in dark. Adjacent
chips differ in *character*, not brightness: a ramp asks "how bright", a family asks "which
green". The tightest pair in the set is `green`/`fern` at ΔE_OK 0.037 (light); the loosest is
`sage`/`forest` at 0.117.

**Why the family grows warm, and why there is no mint swatch.** My first pass put a fifth member
on the blue side of the identity — a spearmint at 163°, `#008058`, 4.97:1. Against `green` it
measures ΔE_OK 0.027: a duplicate with a different label. Constraint 4 settles it — three
distinct beats four near-identical. The cause is structural, not a taste call: the light-mode
floor compresses the whole family into L 0.45–0.55 on a ~20° arc, and Compound's identity
already owns the blue end of that arc; the warm end had room, the cool end did not. The bright
member is therefore **Fern**, not Mint: at 158° it sits on the warm side, and a name that
promises the cool side is the kind of label that makes a picker feel unowned (§3.3 makes the
same correction for `cyan` → `Teal`).

| Swatch | Character | Light / dark accent | Why it is in the family |
|---|---|---|---|
| `green` | Sea green, the identity | `#007a61` / `#129a78` | Compound's `colorGreen900`. Not a choice — the theme's own accent, and the reason a family exists at all. Every other member is an override of it. |
| `fern` | Spring green, saturated | `#00804f` / `#22b977` | The mark's mid-gradient at 158°, chroma 0.123 — the most chromatic member. The one for a user who wants Stoa's green to read as green at 16dp rather than as teal, which is what `colorGreen900` does. |
| `sage` | Stone green, muted | `#5b7a6c` / `#749385` | The only low-chroma member (0.042). For a user who wants the accent quieter than the brand without leaving its hue. In dark mode it is the quietest accent in the set. |
| `forest` | Deep leaf, darkest | `#236438` / `#4e8e5f` | The mark's bright-stop hue taken down to 7.12:1 — the legibility member (direct sun, projector, an unread dot on a white list). In dark mode it is the deepest accent that still clears 3:1 (4.75); depth below that is not available on a dark canvas. |

**Ink is mode-constant.** Light bubbles carry `#101317` on the wash; dark bubbles carry
`#ffffff` on the plane — identical to the pinned `green` pair. A hue-tinted ink would make
`green` an outlier or force an ink per member, and buys nothing the gates do not already give
(12.64–13.72 light, 11.93–12.42 dark on their own bubbles).

**Bubble bands.** Light washes sit at `Y` 0.663–0.717, 1.37–1.47:1 against the white canvas —
the pinned band (`#86e5c8` is 1.49), and at L 0.854–0.885, the bottom of rule 4's 0.85–0.93.
Dark planes sit at `Y` 0.0346–0.0390, 5.4–6.1× the canvas — again the pinned band (`#004332` is
6.6×), and deeper than rule 3's 1.5–4× for the marketplace themes. That is deliberate: stoa's
canvas is deeper and its shipped bubble was already 6.6×. The family inherits stoa's band
instead of re-deriving a shallower one, because moving it would move `green` — which constraint
1 forbids.

**Every member survives F2's fix without a ramp override.** Light accents are held at ≥4.72:1
and dark accents at ≥4.75:1, so the `+8%` / `−8%` HSL lightness shift in `deriveRamp` still
clears 3:1. Thinnest measured margin in the family: `fern` light, 3.05:1. That is why no member
needs `rampOverrides` for `iconAccentTertiary` — the alternative F2 fix was pinning, which for a
family would have meant hundreds of hand-verified hexes.

**The identity link — and why `ModePalette.link` cannot carry this family.** On the untouched
install the link is Compound's own `textLinkExternal`: `LightColorTokens.colorBlue1100`
`#064ab1` / `DarkColorTokens.colorBlue1100` `#7aacf4`. It is a *blue*, and it clears the new gate
on the stock bubble (6.38 / 5.30), so `default` needs no override and constraint 1 holds.
Nobody should "fix" that blue to green; it is the identity, not a gap. Second fact: stoa's mode
palettes are `null` (the identity short-circuit), so a mode-level `link` would recolour the
untouched install — the one thing this round may not do. The family's links must therefore be
carried per swatch, `swatch[mode].link`, which is a bundle-schema addition for the remediation
round, not a `ModePalette.link` value.

**Caveat, stated plainly.** `curate.py:_swatch_side()` copies only `accent` and `message` into
the bundle, so the `link` / `linkVsMessageBg` keys in §10 are inert today — this document reads
them, the emitter drops them. They do not make F3 go away; they are the values the gate needs
once it is wired. The keys are additive (the emitter builds a fresh dict from named fields and
never validates palette-side keys), so re-running `scripts/stoa-themes/` is safe and yields the
same four bundles with three extra stoa swatches.

Verified, not asserted: `build_bundle` / `validate_bundle` / `check_gates` were run in memory
over this exact block (nothing written) — validation clean, gates clean, output
byte-deterministic, `rampOverrides` still attaching to `green` alone, and the emitted swatch
sides carrying exactly `accent` + `message` (which is the caveat above, confirmed). One
operational note: `palette.json` currently mirrors §10 for stoa byte-for-byte, so it must be
re-synced from this block before the next `curate.py build`. Re-running against the stale mirror
would emit the old one-swatch bundle and no error.

**Consequence for Architekton (Phase 3) — replaces the Round B v1 instruction.** The Accent row
now renders under stoa: five entries, four of them accent-bearing, so the `size <= 1` guard no
longer fires and F8 is closed by data rather than by a UI change. Two follow-ons: (a) every
entry is dual-mode, so `fern` selected in light still renders a ring after a mode toggle — the
F4 class of bug cannot occur on this theme; (b) the settings list now shows four accent chips
and five message chips where it showed one and two, so the row height needs checking at F5's
48dp target. Compound's other ten ramps remain a v2 conversation and still want
Compound-derived ramps, not a derivation pass.

### 3.2 github-dark-colorblind — 6 accent swatches

Canvas `#ffffff` / `#0d1117`, textPrimary `#1f2328` / `#e6edf3`. Default accent **blue**.

| Swatch | Mode | Accent | Acc:canvas | msg bg | msg fg | fg:bg | tp:bg |
|---|---|---|---|---|---|---|---|
| default | light | — | — | `#f6f8fa` | `#1f2328` | 14.84 | 14.84 |
| default | dark | — | — | `#21262d` | `#e6edf3` | 12.88 | 12.88 |
| blue | light | `#0969da` | 5.19 | `#b2d2ff` | `#101317` | 12.02 | 10.20 |
| blue | dark | `#2f81f7` | 5.05 | `#053474` | `#ffffff` | 12.00 | 10.16 |
| red | light | `#cf222e` | 5.36 | `#ffbcb6` | `#101317` | 11.64 | 9.87 |
| red | dark | `#ff7b72` | 7.51 | `#691213` | `#ffffff` | 12.38 | 10.48 |
| green | light | `#116329` | 7.39 | `#a2e2ab` | `#101317` | 12.42 | 10.53 |
| green | dark | `#3fb950` | 7.45 | `#00450f` | `#ffffff` | 11.30 | 9.56 |
| yellow | light | `#9a6700` | 4.87 | `#f6c684` | `#101317` | 11.82 | 10.03 |
| yellow | dark | `#d29922` | 7.50 | `#4b3300` | `#ffffff` | 11.85 | 10.03 |
| magenta | light | `#8250df` | 5.05 | `#d3c6ff` | `#101317` | 11.79 | 10.00 |
| magenta | dark | `#bc8cff` | 7.51 | `#44236a` | `#ffffff` | 12.39 | 10.49 |
| cyan | light | `#1b7c83` | 4.93 | `#77e3ec` | `#101317` | 12.40 | 10.52 |
| cyan | dark | `#39c5cf` | 9.07 | `#004145` | `#ffffff` | 11.40 | 9.65 |

This is the most comfortable theme in the set: every light accent is already dark enough to
serve as bubble ink (Primer builds its light palette around dark-on-light text), so the pairs
are Primer's own `*0` surface scales with Primer's deep scale as ink. Light bgs `#ddf4ff`,
`#ffebe9`, `#dafbe1`, `#fff8c5`, `#fbefff` are Primer `blue0/red0/green0/yellow0/purple0`;
inks `#0a3069`, `#82071e`, `#3e1f79` are Primer's own deep syntax tokens. Only cyan needs a
curated pair because Primer has no cyan scale — `#eef8f9` / `#0f4b52` are lightness moves on
`#1b7c83`'s hue.

Yellow light is **`#9a6700`, not `ansiYellow` `#4d2d00`**. `#4d2d00` passes contrast (12.6:1) but
it is a brown; at 16dp it reads brown, not yellow. `#9a6700` is the value Primer's own light
theme uses for attention and warning foreground (`notificationsWarningIcon.foreground`,
`gitDecoration.modifiedResourceForeground`, `debugConsole.sourceForeground`) — the same amber
hue in the accent register, clearing 4.87:1. Substitution recorded in `rejected`.

### 3.3 catppuccin-mocha — 7 accent swatches, 3 of them dark-only

Canvas `#eff1f5` / `#1e1e2e`, textPrimary `#4c4f69` / `#cdd6f4`. Default accent **mauve**.

| Swatch | Mode | Accent | Acc:canvas | msg bg | msg fg | fg:bg | tp:bg |
|---|---|---|---|---|---|---|---|
| default | light | — | — | `#ccd0da` | `#4c4f69` | 5.17 | 5.17 |
| default | dark | — | — | `#313244` | `#cdd6f4` | 8.69 | 8.69 |
| mauve | light | `#8839ef` | 4.79 | `#d4c5ff` | `#101317` | 11.73 | 5.03 |
| mauve | dark | `#cba6f7` | 8.07 | `#472269` | `#ffffff` | 12.35 | 8.54 |
| red | light | `#d20f39` | 4.80 | `#ffbbba` | `#101317` | 11.59 | 4.97 |
| red | dark | `#f38ba8` | 7.08 | `#661032` | `#ffffff` | 12.46 | 8.62 |
| green | dark only | `#a6e3a1` | 11.03 | `#004601` | `#ffffff` | 11.19 | 7.74 |
| yellow | dark only | `#f9e2af` | 12.91 | `#483500` | `#ffffff` | 11.77 | 8.14 |
| blue | light | `#1e66f5` | 4.34 | `#b6d0ff` | `#101317` | 11.93 | 5.12 |
| blue | dark | `#89b4fa` | 7.79 | `#0b3474` | `#ffffff` | 11.95 | 8.26 |
| pink | dark only | `#f5c2e7` | 10.74 | `#5b174f` | `#ffffff` | 12.50 | 8.64 |
| cyan (Teal) | light | `#179299` | 3.31 | `#77e3ea` | `#101317` | 12.38 | 5.31 |
| cyan (Teal) | dark | `#89dceb` | 10.54 | `#004049` | `#ffffff` | 11.48 | 7.94 |

**Light: 5 swatches. Dark: 8** (7 hues + default). Green, yellow and pink are absent from
light because their Latte values fail 3:1 (2.96, 2.31, 2.34 — recorded in `rejected`). They
are not dropped from the theme; they are absent from the light list only.

Mauve is the default because mauve *is* Catppuccin's identity accent (`ui.primary` in Mocha,
`sidebarPrimary`, `ring`). Mocha's dark bubble band sits between `base` `#1e1e2e` (L 0.014)
and `surface0` `#313244` (L 0.034); the hue-warmed picks land at L 0.019–0.030, so the bubble
is a Catppuccin surface with the hue turned up — Catppuccin's own grammar is neutral surfaces
plus colourful foreground, and this keeps the neutral-surface part. `cyan` is labelled
**Teal** because Latte's `#179299` / Mocha's `#89dceb` are teal, not cyan; calling a teal chip
"cyan" is the kind of label that makes a picker feel unowned.

Default light at 5.17 is the thinnest default in the set — it is `surface0`/`text`, exactly as
Catppuccin ships it. Passes; noted so it is not mistaken for an error later.

### 3.4 one-dark-pro — 6 accent swatches

Canvas `#fafafa` / `#282c34`, textPrimary `#383a42` / `#abb2bf`. Default accent **blue**.

| Swatch | Mode | Accent | Acc:canvas | msg bg | msg fg | fg:bg | tp:bg |
|---|---|---|---|---|---|---|---|
| default | light | — | — | `#e9eaeb` | `#383a42` | 9.41 | 9.41 |
| default | dark | — | — | `#3e4451` | `#abb2bf` | 4.58 | 4.58 |
| blue | light | `#4078f2` | 3.88 | `#b7d0ff` | `#101317` | 11.95 | 7.28 |
| blue | dark | `#61afef` | 5.92 | `#003b61` | `#ffffff` | 11.68 | 5.48 |
| red | light | `#e45649` | 3.51 | `#ffbcb3` | `#101317` | 11.61 | 7.07 |
| red | dark | `#e06c75` | 4.38 | `#681020` | `#ffffff` | 12.47 | 5.85 |
| green | light | `#50a14f` | 3.07 | `#a8e1a5` | `#101317` | 12.40 | 7.55 |
| green | dark | `#98c379` | 6.94 | `#234200` | `#ffffff` | 11.35 | 5.32 |
| yellow | light | `#986801` | 4.66 | `#f4c783` | `#101317` | 11.83 | 7.20 |
| yellow | dark | `#e5c07b` | 8.10 | `#4a3400` | `#ffffff` | 11.78 | 5.53 |
| magenta | light | `#a626a4` | 5.86 | `#f4b8f0` | `#101317` | 11.49 | 7.00 |
| magenta | dark | `#c678dd` | 4.75 | `#511d5f` | `#ffffff` | 12.42 | 5.83 |
| cyan | light | `#0184bc` | 4.00 | `#9cd8ff` | `#101317` | 12.13 | 7.39 |
| cyan | dark | `#56b6c2` | 5.91 | `#004047` | `#ffffff` | 11.51 | 5.40 |

The two thin values to know about: **green light 3.07** (One Light's `#50a14f` is simply that
light) and **default dark bubble 4.58** (`#3e4451` is the deepest neutral One Dark ships
before it stops reading as a surface). Both pass; neither has room for a darker choice later.
If either gets nudged in Phase 2, re-run the gate — there is no headroom.

This theme is where the dark bubble band runs deepest (L 0.012–0.022, below the `#282c34`
canvas at 0.025). That is rule 5 doing its work: `#abb2bf` is a *dim* foreground (L 0.444), so
Gate B caps the bubble bg at L 0.0598 and the bright-hue fg pushes it lower still. A One Dark
bubble is a recessed tinted well, not a raised card. It is the one theme where the bubble
sits below the canvas, and it is deliberate.

---

## 4. Defaults

| Theme | Default accent | Default message |
|---|---|---|
| stoa | `green` | `default` |
| github-dark-colorblind | `blue` (`#2f81f7` / `#0969da`) | `default` |
| catppuccin-mocha | `mauve` (`#cba6f7` / `#8839ef`) | `default` |
| one-dark-pro | `blue` (`#61afef` / `#4078f2`) | `default` |

Every theme defaults its message to `default` — the theme's neutral bubble — because a themed
install should not silently recolour the user's own messages. The accent default is each
theme's signature hue: the one the theme's `ui.primary` points at. `defaultMessageSwatch` is
`default` for all four, including stoa, matching spec B3.

`default` is present in every theme as a first-class swatch (with real `bg`/`fg` and measured
ratios), not as a special case in the picker: GitHub's default bubble is `#f6f8fa`/`#21262d`,
Catppuccin's is `surface0`, One Dark's is its `muted`. A theme's "neutral bubble" is a
different colour in each theme, and the schema should say so rather than reaching for
Compound's gray under a Catppuccin shell.

---

## 5. Stoa identity pin

`stoaIdentityRamp` in the JSON pins **all 22 accent-family fields, both modes**, to the exact
Compound token each already resolves to — `LightColorTokens` / `DarkColorTokens`, generated
from compound v10.2.3. Field names are `SemanticColors` names; each entry carries `hex` and
the `token` it came from so the Phase 1 unit test can assert field-for-field equality against
`compoundColorsLight` / `compoundColorsDark`.

Two details the pin must preserve, because a naive derivation loses them:

- **Alpha fields carry alpha.** `bgAccentSelected` is `#1c00b85c` in light (12% `colorAlphaGreen300`) and `#ff002412` in dark. `gradientSubtleStop1-5` are `#6904b96a`, `#3b07b661`, `#1c00b85c`, `#0f16bb69`, `#0816bb79` light and fully-opaque dark greens. `gradientSubtleStop6` is `#00000000` both modes. These are `ColorHex` values with alpha and must round-trip through the parser, not through a hex-trimming path.
- **The gradient runs in opposite directions per mode.** Light `gradientActionStop1-4` is Green500 → 700 → 900 → 1100 (light to dark); dark is Green1100 → 900 → 700 → 500 (bright to deep). The ramp direction inverts, and the pin encodes that rather than normalising it.

The light and dark accent *swatch* values also differ — `#007a61` light, `#129a78` dark, both
`colorGreen900`. Same token, different ramp. The pin keeps them separate.

---

## 6. Rejected swatches

| Theme | Swatch | Mode | Value | Acc:canvas | Reason |
|---|---|---|---|---|---|
| catppuccin-mocha | green | light | `#40a02b` | 2.96 | Fails 3:1 on `#eff1f5`. Dark-only. |
| catppuccin-mocha | yellow | light | `#df8e1d` | 2.31 | Fails 3:1. Dark-only. |
| catppuccin-mocha | pink | light | `#ea76cb` | 2.34 | Fails 3:1. Dark-only. |
| github-dark-colorblind | yellow | light | `#4d2d00` | 12.6 | Passes but reads brown at 16dp. Substituted `attention.fg` `#9a6700` (4.87:1). |
| stoa | green | light | `#0bc491` | 2.15 | Compound Green700 is the hover/display step, not the accent step. Stays pinned in `borderAccentSubtle` / `gradientActionStop2`. |
| stoa | mint (spearmint) | light | `#008058` | 4.97 | Passes every gate but measures ΔE_OK 0.027 against `green` `#007a61` in light mode — a fifth chip that is a duplicate of the first. Dropped; the family grows warm instead (§3.1.1). |
| stoa | lighter members on the warm side | light | — | — | Any member light enough (≥3.6:1) to separate from the set by lightness drops its derived `iconAccentTertiary` below 3:1 at the +8% L shift. The family holds a 4.72 floor so no member needs a ramp override. |
| stoa | 9 non-green Compound ramps | both | — | — | Available and in-family by provenance, still deliberately not shipped: the owner's ruling is a *green family*, not eleven accents. They remain a v2 conversation and want Compound-derived ramps, not a derivation pass (§3.1). |

Also considered and not used: **Catppuccin `peach` `#fab387` / Latte `#fe640b`** as an eighth
swatch. It is an official Catppuccin accent and absent from the ANSI-16 block the spec names
as swatch material (B1 receipt 2). Adding it would mean arbitrating which non-ANSI palette
members count, for a hue that duplicates orange-leaning red at 16dp. Left out; noted so the
omission is a decision rather than an oversight.

---

## 7. Padlock pair (open question 1 — resolved)

Owner ruling: fixed pastel burnt orange when unencrypted (`LockOff`), fixed pastel mint green
when encrypted (`Lock`), theme-independent. The four hexes below are the **glyph** colours —
two per mode, as asked. The disc is a fifth and sixth value, and it has to be specified
because the glyph needs a field to sit on.

| Mode | State | Glyph | Disc | Glyph:disc | Glyph:canvas (min across 4 themes) |
|---|---|---|---|---|---|
| light | unencrypted | `#7a3a16` | `#fbe6d8` | 7.12 | 7.60 (catppuccin) |
| light | encrypted | `#1e6b52` | `#e2f7ee` | 5.72 | 5.66 (catppuccin) |
| dark | unencrypted | `#f0b894` | `#3a1c0c` | 8.87 | 7.99 (one-dark) |
| dark | encrypted | `#b7efda` | `#0e2e23` | 11.42 | 10.91 (one-dark) |

Per-theme figures for all four themes are in the JSON (`glyphVsCanvas`, `discVsCanvas`) —
minimums above, full set there.

**The interpretation, stated plainly.** "Pastel" describes the register; the glyph is the
Lock/LockOff icon. A pastel glyph on a pastel field cannot clear 3:1 in either mode, so the
badge is built the way Compound already builds it: **a soft tinted disc as field, a
high-contrast glyph as signal.** The disc stays near the canvas in every theme; the glyph
carries 5.66:1–14.75:1 against the canvas and 5.72:1–11.42:1 against its own disc. State is
read from glyph colour *and* glyph shape, so it survives grayscale.

| | Burnt orange | Mint |
|---|---|---|
| Hue | ~22° | ~160° |
| Light glyph | `#7a3a16` | `#1e6b52` |
| Light disc | `#fbe6d8` | `#e2f7ee` |
| Dark glyph | `#f0b894` | `#b7efda` |
| Dark disc | `#3a1c0c` | `#0e2e23` |

**What this costs, honestly.** The discs measure 1.01–1.29 against every one of the eight
canvases. They are not badge-shaped objects; they are a warm/cool halo behind the lock. That is
the current app's own pattern — `bgBadgeInfo` on light is `colorBlue400`, a pale blue at
roughly this ratio, with `iconInfoPrimary` carrying the meaning — so this is a reroute, not a
new visual grammar. If the owner wants the disc itself to read as a badge at 3:1, the light
disc must darken to about L 0.25 and the pastel register is gone. I recommend keeping the soft
field; a 16dp badge that out-shouts the top bar is a worse outcome than a quiet halo.

Two consequences for Phase 2, both cheaper to state now than to discover in a golden diff:

- The ruling **supersedes** spec Phase 2's `bgAccentSubtle` / `iconAccentPrimary` reroute. The
  padlock is no longer an accent reader, so `RoomEncryptionBadge` takes fixed colours and the
  acceptance criterion "padlock follows the selected accent" is **withdrawn** for #12 —
  amendment 9 needs restating as "the padlock reads identically under all four themes." The
  Phase 4 evidence table should assert *sameness across themes*, not *change with accent*.
- The padlock no longer changes when the accent changes, so its goldens only move once, at
  Phase 2, and then never again. Fewer themed goldens than the spec budgeted.

---

## 8. Splash

**Confirmed background: `#09664d`.** Solid, no gradient.

That is the master's own dark stop. The brief's proposed `#224d43` is not in the file
(correction 0.1), so "confirming it" means rejecting it: it would put the splash a different
green from the app icon, and the launch frame would visibly jump to the icon's green on first
frame.

| | `#09664d` (chosen) | `#224d43` (proposed) |
|---|---|---|
| Cream structure `#f6f3ef` | 6.29:1 | 8.59:1 |
| Cream discs `#ece7df` | 5.65:1 | 7.72:1 |

`#09664d` clears 4.5:1 for both cream tones, so the mark reads at text-grade contrast, not
just graphic-grade. `#224d43` has more headroom but buys it by leaving the mark's palette — and
for a 288dp splash the difference between 5.65:1 and 7.72:1 is not a legibility problem, it is
a colour-consistency problem. Consistency wins.

The mark keeps both creams: `#f6f3ef` for roof, lintel, pillars and speech bubble; `#ece7df`
for the two discs. Flattening them to one cream would erase the discs' relationship to the
structure, which is the one bit of tonal modelling the mark has.

### Icon geometry — Android 12+ `windowSplashScreenAnimatedIcon`

| Parameter | Value |
|---|---|
| Canvas | 288 × 288 dp |
| Icon box | 192 × 192 dp, inset 48 dp each side (the inner 2/3 of the canvas) |
| Mark | 128 × 128 dp, inset 32 dp inside the icon box, 80 dp from canvas edge |
| Optical nudge | −3 dp on Y |

Why 128 dp holds: the master's cream content occupies 62.9% × 66.3% of its 612 viewBox
(x 115→500, y 117.5→523.5). At a 128 dp box that is 80.5 × 84.9 dp of actual ink, comfortably
inside the 90.5 dp square that inscribes in a 128 dp circular mask. The mark can use the full
guaranteed-visible diameter without clipping its corners — the safe zone is doing no work
because the artwork is already inset.

The nudge is because the content is **not** optically centred in its own viewBox: the ink
centres at y 320.5 against a 306 centre, 2.37% low. At 128 dp that is 3.0 dp of sag. Every
Android launcher masks and centres geometrically; without the nudge the stoa mark reads
slightly sunk. That is the kind of 3dp a 3D artist will notice and a screenshot diff will not.

---

## 9. Theme rows

Order for the settings list, default pinned first, then by how far from the app's own identity:

1. **stoa** — default
2. **github-dark-colorblind**
3. **catppuccin-mocha**
4. **one-dark-pro**

Chips per row (3–5, rendered against the theme's own `bgCanvasDefault`):

| # | Theme | Chips |
|---|---|---|
| 1 | stoa | `#129a78` `#22b977` `#749385` `#4e8e5f` |
| 2 | github-dark-colorblind | `#2f81f7` `#3fb950` `#d29922` `#bc8cff` `#ff7b72` |
| 3 | catppuccin-mocha | `#cba6f7` `#f38ba8` `#a6e3a1` `#f9e2af` `#89b4fa` |
| 4 | one-dark-pro | `#61afef` `#98c379` `#e5c07b` `#c678dd` `#e06c75` |

Stoa's row now leads with its default accent (`green`) followed by the three family members, so
all four rows work the same way: the strip previews the accents a user can actually pick under
that theme. The earlier "four steps of one ramp" fill existed only because the theme had one
accent, and a one-chip strip looks broken.

Chip colours are the **dark-side** values for the three dark themes, since that is the mode
most installs will land in and the mode the row is most likely rendered in. The strip is a
preview of the palette, not of the current mode — spec A6 says "the theme's palette rendered as
chips against the theme's own background colour," and a palette preview that changes hue as
you toggle mode would be showing the wrong thing.

---

## 10. Machine-readable palette

Everything above, plus the measured ratios, the identity pin, provenance and the rejected
list. `scripts/stoa-themes/` consumes this block directly — no prose parsing.

```json
{
  "$schema": "stoa.palette/round-b/1",
  "themes": [
    {
      "id": "stoa",
      "canvas": {
        "light": "#ffffff",
        "dark": "#101317"
      },
      "textPrimary": {
        "light": "#1b1d22",
        "dark": "#ebeef2"
      },
      "defaultAccentSwatch": "green",
      "defaultMessageSwatch": "default",
      "swatches": [
        {
          "id": "default",
          "name": "Default",
          "light": {
            "accent": null,
            "accentVsCanvas": null,
            "identity": true,
            "message": {
              "bg": "#e1e6ec",
              "fg": "#1b1d22"
            },
            "messageFgVsBg": 13.43,
            "textPrimaryVsMessageBg": 13.43,
            "link": "#064ab1",
            "linkVsMessageBg": 6.38,
            "passesGates": true
          },
          "dark": {
            "accent": null,
            "accentVsCanvas": null,
            "identity": true,
            "message": {
              "bg": "#323539",
              "fg": "#ebeef2"
            },
            "messageFgVsBg": 10.59,
            "textPrimaryVsMessageBg": 10.59,
            "link": "#7aacf4",
            "linkVsMessageBg": 5.3,
            "passesGates": true
          }
        },
        {
          "id": "green",
          "name": "Green",
          "light": {
            "accent": "#007a61",
            "accentVsCanvas": 5.31,
            "identity": false,
            "message": {
              "bg": "#86e5c8",
              "fg": "#101317"
            },
            "messageFgVsBg": 12.47,
            "textPrimaryVsMessageBg": 11.29,
            "link": "#005846",
            "linkVsMessageBg": 5.66,
            "passesGates": true
          },
          "dark": {
            "accent": "#129a78",
            "accentVsCanvas": 5.25,
            "identity": false,
            "message": {
              "bg": "#004332",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.36,
            "textPrimaryVsMessageBg": 9.76,
            "link": "#6ddfba",
            "linkVsMessageBg": 6.98,
            "passesGates": true
          }
        },
        {
          "id": "fern",
          "name": "Fern",
          "light": {
            "accent": "#00804f",
            "accentVsCanvas": 5.0,
            "identity": false,
            "message": {
              "bg": "#6fecaa",
              "fg": "#101317"
            },
            "messageFgVsBg": 12.64,
            "textPrimaryVsMessageBg": 11.45,
            "link": "#005a36",
            "linkVsMessageBg": 5.67,
            "passesGates": true
          },
          "dark": {
            "accent": "#22b977",
            "accentVsCanvas": 7.34,
            "identity": false,
            "message": {
              "bg": "#004025",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.93,
            "textPrimaryVsMessageBg": 10.25,
            "link": "#56de9a",
            "linkVsMessageBg": 6.99,
            "passesGates": true
          }
        },
        {
          "id": "sage",
          "name": "Sage",
          "light": {
            "accent": "#5b7a6c",
            "accentVsCanvas": 4.72,
            "identity": false,
            "message": {
              "bg": "#c1e2d2",
              "fg": "#101317"
            },
            "messageFgVsBg": 13.37,
            "textPrimaryVsMessageBg": 12.11,
            "link": "#3e584c",
            "linkVsMessageBg": 5.57,
            "passesGates": true
          },
          "dark": {
            "accent": "#749385",
            "accentVsCanvas": 5.55,
            "identity": false,
            "message": {
              "bg": "#293932",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 12.17,
            "textPrimaryVsMessageBg": 10.46,
            "link": "#abccbc",
            "linkVsMessageBg": 7.01,
            "passesGates": true
          }
        },
        {
          "id": "forest",
          "name": "Forest",
          "light": {
            "accent": "#236438",
            "accentVsCanvas": 7.12,
            "identity": false,
            "message": {
              "bg": "#acebba",
              "fg": "#101317"
            },
            "messageFgVsBg": 13.61,
            "textPrimaryVsMessageBg": 12.32,
            "link": "#295d38",
            "linkVsMessageBg": 5.65,
            "passesGates": true
          },
          "dark": {
            "accent": "#4e8e5f",
            "accentVsCanvas": 4.75,
            "identity": false,
            "message": {
              "bg": "#193b23",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 12.42,
            "textPrimaryVsMessageBg": 10.67,
            "link": "#8fd19f",
            "linkVsMessageBg": 6.97,
            "passesGates": true
          }
        }
      ],
      "modeAvailability": "dual",
      "rowChips": [
        "#129a78",
        "#22b977",
        "#749385",
        "#4e8e5f"
      ],
      "provenance": {
        "dark": "local: compound v10.2.3 (identity mapping, no bundle palette)",
        "light": "local: compound v10.2.3 (identity mapping, no bundle palette)"
      },
      "accentCount": {
        "light": 5,
        "dark": 5
      }
    },
    {
      "id": "github-dark-colorblind",
      "canvas": {
        "light": "#ffffff",
        "dark": "#0d1117"
      },
      "textPrimary": {
        "light": "#1f2328",
        "dark": "#e6edf3"
      },
      "defaultAccentSwatch": "blue",
      "defaultMessageSwatch": "default",
      "swatches": [
        {
          "id": "default",
          "name": "Default",
          "light": {
            "accent": null,
            "accentVsCanvas": null,
            "identity": true,
            "message": {
              "bg": "#f6f8fa",
              "fg": "#1f2328"
            },
            "messageFgVsBg": 14.84,
            "textPrimaryVsMessageBg": 14.84,
            "passesGates": true
          },
          "dark": {
            "accent": null,
            "accentVsCanvas": null,
            "identity": true,
            "message": {
              "bg": "#21262d",
              "fg": "#e6edf3"
            },
            "messageFgVsBg": 12.88,
            "textPrimaryVsMessageBg": 12.88,
            "passesGates": true
          }
        },
        {
          "id": "blue",
          "name": "Blue",
          "light": {
            "accent": "#0969da",
            "accentVsCanvas": 5.19,
            "identity": false,
            "message": {
              "bg": "#b2d2ff",
              "fg": "#101317"
            },
            "messageFgVsBg": 12.02,
            "textPrimaryVsMessageBg": 10.2,
            "passesGates": true
          },
          "dark": {
            "accent": "#2f81f7",
            "accentVsCanvas": 5.05,
            "identity": false,
            "message": {
              "bg": "#053474",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 12.0,
            "textPrimaryVsMessageBg": 10.16,
            "passesGates": true
          }
        },
        {
          "id": "red",
          "name": "Red",
          "light": {
            "accent": "#cf222e",
            "accentVsCanvas": 5.36,
            "identity": false,
            "message": {
              "bg": "#ffbcb6",
              "fg": "#101317"
            },
            "messageFgVsBg": 11.64,
            "textPrimaryVsMessageBg": 9.87,
            "passesGates": true
          },
          "dark": {
            "accent": "#ff7b72",
            "accentVsCanvas": 7.51,
            "identity": false,
            "message": {
              "bg": "#691213",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 12.38,
            "textPrimaryVsMessageBg": 10.48,
            "passesGates": true
          }
        },
        {
          "id": "green",
          "name": "Green",
          "light": {
            "accent": "#116329",
            "accentVsCanvas": 7.39,
            "identity": false,
            "message": {
              "bg": "#a2e2ab",
              "fg": "#101317"
            },
            "messageFgVsBg": 12.42,
            "textPrimaryVsMessageBg": 10.53,
            "passesGates": true
          },
          "dark": {
            "accent": "#3fb950",
            "accentVsCanvas": 7.45,
            "identity": false,
            "message": {
              "bg": "#00450f",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.3,
            "textPrimaryVsMessageBg": 9.56,
            "passesGates": true
          }
        },
        {
          "id": "yellow",
          "name": "Yellow",
          "light": {
            "accent": "#9a6700",
            "accentVsCanvas": 4.87,
            "identity": false,
            "message": {
              "bg": "#f6c684",
              "fg": "#101317"
            },
            "messageFgVsBg": 11.82,
            "textPrimaryVsMessageBg": 10.03,
            "passesGates": true
          },
          "dark": {
            "accent": "#d29922",
            "accentVsCanvas": 7.5,
            "identity": false,
            "message": {
              "bg": "#4b3300",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.85,
            "textPrimaryVsMessageBg": 10.03,
            "passesGates": true
          }
        },
        {
          "id": "magenta",
          "name": "Magenta",
          "light": {
            "accent": "#8250df",
            "accentVsCanvas": 5.05,
            "identity": false,
            "message": {
              "bg": "#d3c6ff",
              "fg": "#101317"
            },
            "messageFgVsBg": 11.79,
            "textPrimaryVsMessageBg": 10.0,
            "passesGates": true
          },
          "dark": {
            "accent": "#bc8cff",
            "accentVsCanvas": 7.51,
            "identity": false,
            "message": {
              "bg": "#44236a",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 12.39,
            "textPrimaryVsMessageBg": 10.49,
            "passesGates": true
          }
        },
        {
          "id": "cyan",
          "name": "Cyan",
          "light": {
            "accent": "#1b7c83",
            "accentVsCanvas": 4.93,
            "identity": false,
            "message": {
              "bg": "#77e3ec",
              "fg": "#101317"
            },
            "messageFgVsBg": 12.4,
            "textPrimaryVsMessageBg": 10.52,
            "passesGates": true
          },
          "dark": {
            "accent": "#39c5cf",
            "accentVsCanvas": 9.07,
            "identity": false,
            "message": {
              "bg": "#004145",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.4,
            "textPrimaryVsMessageBg": 9.65,
            "passesGates": true
          }
        }
      ],
      "modeAvailability": "dual",
      "rowChips": [
        "#2f81f7",
        "#3fb950",
        "#d29922",
        "#bc8cff",
        "#ff7b72"
      ],
      "provenance": {
        "dark": "https://superset.sh/marketplace/themes/github-dark-colorblind.json",
        "light": "https://github.com/primer/github-vscode-theme (themes/github-light-default, ansi16 + tokenColors)"
      },
      "accentCount": {
        "light": 7,
        "dark": 7
      }
    },
    {
      "id": "catppuccin-mocha",
      "canvas": {
        "light": "#eff1f5",
        "dark": "#1e1e2e"
      },
      "textPrimary": {
        "light": "#4c4f69",
        "dark": "#cdd6f4"
      },
      "defaultAccentSwatch": "mauve",
      "defaultMessageSwatch": "default",
      "swatches": [
        {
          "id": "default",
          "name": "Default",
          "light": {
            "accent": null,
            "accentVsCanvas": null,
            "identity": true,
            "message": {
              "bg": "#ccd0da",
              "fg": "#4c4f69"
            },
            "messageFgVsBg": 5.17,
            "textPrimaryVsMessageBg": 5.17,
            "passesGates": true
          },
          "dark": {
            "accent": null,
            "accentVsCanvas": null,
            "identity": true,
            "message": {
              "bg": "#313244",
              "fg": "#cdd6f4"
            },
            "messageFgVsBg": 8.69,
            "textPrimaryVsMessageBg": 8.69,
            "passesGates": true
          }
        },
        {
          "id": "mauve",
          "name": "Mauve",
          "light": {
            "accent": "#8839ef",
            "accentVsCanvas": 4.79,
            "identity": false,
            "message": {
              "bg": "#d4c5ff",
              "fg": "#101317"
            },
            "messageFgVsBg": 11.73,
            "textPrimaryVsMessageBg": 5.03,
            "passesGates": true
          },
          "dark": {
            "accent": "#cba6f7",
            "accentVsCanvas": 8.07,
            "identity": false,
            "message": {
              "bg": "#472269",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 12.35,
            "textPrimaryVsMessageBg": 8.54,
            "passesGates": true
          }
        },
        {
          "id": "red",
          "name": "Red",
          "light": {
            "accent": "#d20f39",
            "accentVsCanvas": 4.8,
            "identity": false,
            "message": {
              "bg": "#ffbbba",
              "fg": "#101317"
            },
            "messageFgVsBg": 11.59,
            "textPrimaryVsMessageBg": 4.97,
            "passesGates": true
          },
          "dark": {
            "accent": "#f38ba8",
            "accentVsCanvas": 7.08,
            "identity": false,
            "message": {
              "bg": "#661032",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 12.46,
            "textPrimaryVsMessageBg": 8.62,
            "passesGates": true
          }
        },
        {
          "id": "green",
          "name": "Green",
          "light": null,
          "dark": {
            "accent": "#a6e3a1",
            "accentVsCanvas": 11.03,
            "identity": false,
            "message": {
              "bg": "#004601",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.19,
            "textPrimaryVsMessageBg": 7.74,
            "passesGates": true
          }
        },
        {
          "id": "yellow",
          "name": "Yellow",
          "light": null,
          "dark": {
            "accent": "#f9e2af",
            "accentVsCanvas": 12.91,
            "identity": false,
            "message": {
              "bg": "#483500",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.77,
            "textPrimaryVsMessageBg": 8.14,
            "passesGates": true
          }
        },
        {
          "id": "blue",
          "name": "Blue",
          "light": {
            "accent": "#1e66f5",
            "accentVsCanvas": 4.34,
            "identity": false,
            "message": {
              "bg": "#b6d0ff",
              "fg": "#101317"
            },
            "messageFgVsBg": 11.93,
            "textPrimaryVsMessageBg": 5.12,
            "passesGates": true
          },
          "dark": {
            "accent": "#89b4fa",
            "accentVsCanvas": 7.79,
            "identity": false,
            "message": {
              "bg": "#0b3474",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.95,
            "textPrimaryVsMessageBg": 8.26,
            "passesGates": true
          }
        },
        {
          "id": "pink",
          "name": "Pink",
          "light": null,
          "dark": {
            "accent": "#f5c2e7",
            "accentVsCanvas": 10.74,
            "identity": false,
            "message": {
              "bg": "#5b174f",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 12.5,
            "textPrimaryVsMessageBg": 8.64,
            "passesGates": true
          }
        },
        {
          "id": "cyan",
          "name": "Teal",
          "light": {
            "accent": "#179299",
            "accentVsCanvas": 3.31,
            "identity": false,
            "message": {
              "bg": "#77e3ea",
              "fg": "#101317"
            },
            "messageFgVsBg": 12.38,
            "textPrimaryVsMessageBg": 5.31,
            "passesGates": true
          },
          "dark": {
            "accent": "#89dceb",
            "accentVsCanvas": 10.54,
            "identity": false,
            "message": {
              "bg": "#004049",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.48,
            "textPrimaryVsMessageBg": 7.94,
            "passesGates": true
          }
        }
      ],
      "modeAvailability": "dual",
      "rowChips": [
        "#cba6f7",
        "#f38ba8",
        "#a6e3a1",
        "#f9e2af",
        "#89b4fa"
      ],
      "provenance": {
        "dark": "https://superset.sh/marketplace/themes/catppuccin-mocha.json",
        "light": "https://raw.githubusercontent.com/catppuccin/palette/main/palette.json (latte, v1.8.0)"
      },
      "accentCount": {
        "light": 5,
        "dark": 8
      }
    },
    {
      "id": "one-dark-pro",
      "canvas": {
        "light": "#fafafa",
        "dark": "#282c34"
      },
      "textPrimary": {
        "light": "#383a42",
        "dark": "#abb2bf"
      },
      "defaultAccentSwatch": "blue",
      "defaultMessageSwatch": "default",
      "swatches": [
        {
          "id": "default",
          "name": "Default",
          "light": {
            "accent": null,
            "accentVsCanvas": null,
            "identity": true,
            "message": {
              "bg": "#e9eaeb",
              "fg": "#383a42"
            },
            "messageFgVsBg": 9.41,
            "textPrimaryVsMessageBg": 9.41,
            "passesGates": true
          },
          "dark": {
            "accent": null,
            "accentVsCanvas": null,
            "identity": true,
            "message": {
              "bg": "#3e4451",
              "fg": "#abb2bf"
            },
            "messageFgVsBg": 4.58,
            "textPrimaryVsMessageBg": 4.58,
            "passesGates": true
          }
        },
        {
          "id": "blue",
          "name": "Blue",
          "light": {
            "accent": "#4078f2",
            "accentVsCanvas": 3.88,
            "identity": false,
            "message": {
              "bg": "#b7d0ff",
              "fg": "#101317"
            },
            "messageFgVsBg": 11.95,
            "textPrimaryVsMessageBg": 7.28,
            "passesGates": true
          },
          "dark": {
            "accent": "#61afef",
            "accentVsCanvas": 5.92,
            "identity": false,
            "message": {
              "bg": "#003b61",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.68,
            "textPrimaryVsMessageBg": 5.48,
            "passesGates": true
          }
        },
        {
          "id": "red",
          "name": "Red",
          "light": {
            "accent": "#e45649",
            "accentVsCanvas": 3.51,
            "identity": false,
            "message": {
              "bg": "#ffbcb3",
              "fg": "#101317"
            },
            "messageFgVsBg": 11.61,
            "textPrimaryVsMessageBg": 7.07,
            "passesGates": true
          },
          "dark": {
            "accent": "#e06c75",
            "accentVsCanvas": 4.38,
            "identity": false,
            "message": {
              "bg": "#681020",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 12.47,
            "textPrimaryVsMessageBg": 5.85,
            "passesGates": true
          }
        },
        {
          "id": "green",
          "name": "Green",
          "light": {
            "accent": "#50a14f",
            "accentVsCanvas": 3.07,
            "identity": false,
            "message": {
              "bg": "#a8e1a5",
              "fg": "#101317"
            },
            "messageFgVsBg": 12.4,
            "textPrimaryVsMessageBg": 7.55,
            "passesGates": true
          },
          "dark": {
            "accent": "#98c379",
            "accentVsCanvas": 6.94,
            "identity": false,
            "message": {
              "bg": "#234200",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.35,
            "textPrimaryVsMessageBg": 5.32,
            "passesGates": true
          }
        },
        {
          "id": "yellow",
          "name": "Yellow",
          "light": {
            "accent": "#986801",
            "accentVsCanvas": 4.66,
            "identity": false,
            "message": {
              "bg": "#f4c783",
              "fg": "#101317"
            },
            "messageFgVsBg": 11.83,
            "textPrimaryVsMessageBg": 7.2,
            "passesGates": true
          },
          "dark": {
            "accent": "#e5c07b",
            "accentVsCanvas": 8.1,
            "identity": false,
            "message": {
              "bg": "#4a3400",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.78,
            "textPrimaryVsMessageBg": 5.53,
            "passesGates": true
          }
        },
        {
          "id": "magenta",
          "name": "Magenta",
          "light": {
            "accent": "#a626a4",
            "accentVsCanvas": 5.86,
            "identity": false,
            "message": {
              "bg": "#f4b8f0",
              "fg": "#101317"
            },
            "messageFgVsBg": 11.49,
            "textPrimaryVsMessageBg": 7.0,
            "passesGates": true
          },
          "dark": {
            "accent": "#c678dd",
            "accentVsCanvas": 4.75,
            "identity": false,
            "message": {
              "bg": "#511d5f",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 12.42,
            "textPrimaryVsMessageBg": 5.83,
            "passesGates": true
          }
        },
        {
          "id": "cyan",
          "name": "Cyan",
          "light": {
            "accent": "#0184bc",
            "accentVsCanvas": 4.0,
            "identity": false,
            "message": {
              "bg": "#9cd8ff",
              "fg": "#101317"
            },
            "messageFgVsBg": 12.13,
            "textPrimaryVsMessageBg": 7.39,
            "passesGates": true
          },
          "dark": {
            "accent": "#56b6c2",
            "accentVsCanvas": 5.91,
            "identity": false,
            "message": {
              "bg": "#004047",
              "fg": "#ffffff"
            },
            "messageFgVsBg": 11.51,
            "textPrimaryVsMessageBg": 5.4,
            "passesGates": true
          }
        }
      ],
      "modeAvailability": "dual",
      "rowChips": [
        "#61afef",
        "#98c379",
        "#e5c07b",
        "#c678dd",
        "#e06c75"
      ],
      "provenance": {
        "dark": "https://superset.sh/marketplace/themes/one-dark-pro.json",
        "light": "https://raw.githubusercontent.com/atom/one-light-syntax/master/styles/colors.less"
      },
      "accentCount": {
        "light": 7,
        "dark": 7
      }
    }
  ],
  "padlock": {
    "light": {
      "unencrypted": {
        "disc": "#fbe6d8",
        "glyph": "#7a3a16",
        "glyphVsDisc": 7.12,
        "discVsCanvas": {
          "stoa": 1.21,
          "github-dark-colorblind": 1.21,
          "catppuccin-mocha": 1.07,
          "one-dark-pro": 1.16
        },
        "glyphVsCanvas": {
          "stoa": 8.59,
          "github-dark-colorblind": 8.59,
          "catppuccin-mocha": 7.6,
          "one-dark-pro": 8.23
        }
      },
      "encrypted": {
        "disc": "#e2f7ee",
        "glyph": "#1e6b52",
        "glyphVsDisc": 5.72,
        "discVsCanvas": {
          "stoa": 1.12,
          "github-dark-colorblind": 1.12,
          "catppuccin-mocha": 1.01,
          "one-dark-pro": 1.07
        },
        "glyphVsCanvas": {
          "stoa": 6.4,
          "github-dark-colorblind": 6.4,
          "catppuccin-mocha": 5.66,
          "one-dark-pro": 6.13
        }
      }
    },
    "dark": {
      "unencrypted": {
        "disc": "#3a1c0c",
        "glyph": "#f0b894",
        "glyphVsDisc": 8.87,
        "discVsCanvas": {
          "stoa": 1.2,
          "github-dark-colorblind": 1.22,
          "catppuccin-mocha": 1.06,
          "one-dark-pro": 1.11
        },
        "glyphVsCanvas": {
          "stoa": 10.63,
          "github-dark-colorblind": 10.8,
          "catppuccin-mocha": 9.36,
          "one-dark-pro": 7.99
        }
      },
      "encrypted": {
        "disc": "#0e2e23",
        "glyph": "#b7efda",
        "glyphVsDisc": 11.42,
        "discVsCanvas": {
          "stoa": 1.27,
          "github-dark-colorblind": 1.29,
          "catppuccin-mocha": 1.12,
          "one-dark-pro": 1.05
        },
        "glyphVsCanvas": {
          "stoa": 14.52,
          "github-dark-colorblind": 14.75,
          "catppuccin-mocha": 12.79,
          "one-dark-pro": 10.91
        }
      }
    }
  },
  "splash": {
    "background": "#09664d",
    "mark": {
      "structure": "#f6f3ef",
      "discs": "#ece7df"
    },
    "contrast": {
      "structureVsBackground": 6.29,
      "discsVsBackground": 5.65
    },
    "proposedAlternative": {
      "hex": "#224d43",
      "structureVsBackground": 8.59,
      "discsVsBackground": 7.72
    },
    "iconCanvasDp": 288,
    "iconBoxDp": 192,
    "iconBoxInsetDp": 48,
    "markDp": 128,
    "markInsetInBoxDp": 32,
    "markInsetFromCanvasDp": 80,
    "opticalCenterNudgeUpDp": 3.0
  },
  "stoaIdentityRamp": {
    "light": {
      "bgAccentHovered": {
        "hex": "#006b52",
        "token": "LightColorTokens.colorGreen1000"
      },
      "bgAccentPressed": {
        "hex": "#005c45",
        "token": "LightColorTokens.colorGreen1100"
      },
      "bgAccentRest": {
        "hex": "#007a61",
        "token": "LightColorTokens.colorGreen900"
      },
      "bgAccentSelected": {
        "hex": "#1c00b85c",
        "token": "LightColorTokens.colorAlphaGreen300"
      },
      "bgAccentSubtle": {
        "hex": "#f1fbf6",
        "token": "LightColorTokens.colorGreen200"
      },
      "bgBadgeAccent": {
        "hex": "#c6eedb",
        "token": "LightColorTokens.colorGreen400"
      },
      "borderAccentPrimary": {
        "hex": "#007a61",
        "token": "LightColorTokens.colorGreen900"
      },
      "borderAccentSubtle": {
        "hex": "#0bc491",
        "token": "LightColorTokens.colorGreen700"
      },
      "gradientActionStop1": {
        "hex": "#98e1c1",
        "token": "LightColorTokens.colorGreen500"
      },
      "gradientActionStop2": {
        "hex": "#0bc491",
        "token": "LightColorTokens.colorGreen700"
      },
      "gradientActionStop3": {
        "hex": "#007a61",
        "token": "LightColorTokens.colorGreen900"
      },
      "gradientActionStop4": {
        "hex": "#005c45",
        "token": "LightColorTokens.colorGreen1100"
      },
      "gradientSubtleStop1": {
        "hex": "#6904b96a",
        "token": "LightColorTokens.colorAlphaGreen500"
      },
      "gradientSubtleStop2": {
        "hex": "#3b07b661",
        "token": "LightColorTokens.colorAlphaGreen400"
      },
      "gradientSubtleStop3": {
        "hex": "#1c00b85c",
        "token": "LightColorTokens.colorAlphaGreen300"
      },
      "gradientSubtleStop4": {
        "hex": "#0f16bb69",
        "token": "LightColorTokens.colorAlphaGreen200"
      },
      "gradientSubtleStop5": {
        "hex": "#0816bb79",
        "token": "LightColorTokens.colorAlphaGreen100"
      },
      "gradientSubtleStop6": {
        "hex": "#00000000",
        "token": "LightColorTokens.colorTransparent"
      },
      "iconAccentPrimary": {
        "hex": "#007a61",
        "token": "LightColorTokens.colorGreen900"
      },
      "iconAccentTertiary": {
        "hex": "#009b78",
        "token": "LightColorTokens.colorGreen800"
      },
      "textActionAccent": {
        "hex": "#007a61",
        "token": "LightColorTokens.colorGreen900"
      },
      "textBadgeAccent": {
        "hex": "#005c45",
        "token": "LightColorTokens.colorGreen1100"
      }
    },
    "dark": {
      "bgAccentHovered": {
        "hex": "#17ac84",
        "token": "DarkColorTokens.colorGreen1000"
      },
      "bgAccentPressed": {
        "hex": "#1fc090",
        "token": "DarkColorTokens.colorGreen1100"
      },
      "bgAccentRest": {
        "hex": "#129a78",
        "token": "DarkColorTokens.colorGreen900"
      },
      "bgAccentSelected": {
        "hex": "#ff002412",
        "token": "DarkColorTokens.colorAlphaGreen300"
      },
      "bgAccentSubtle": {
        "hex": "#001f0e",
        "token": "DarkColorTokens.colorGreen200"
      },
      "bgBadgeAccent": {
        "hex": "#002e1b",
        "token": "DarkColorTokens.colorGreen400"
      },
      "borderAccentPrimary": {
        "hex": "#129a78",
        "token": "DarkColorTokens.colorGreen900"
      },
      "borderAccentSubtle": {
        "hex": "#005a43",
        "token": "DarkColorTokens.colorGreen700"
      },
      "gradientActionStop1": {
        "hex": "#1fc090",
        "token": "DarkColorTokens.colorGreen1100"
      },
      "gradientActionStop2": {
        "hex": "#129a78",
        "token": "DarkColorTokens.colorGreen900"
      },
      "gradientActionStop3": {
        "hex": "#005a43",
        "token": "DarkColorTokens.colorGreen700"
      },
      "gradientActionStop4": {
        "hex": "#003d29",
        "token": "DarkColorTokens.colorGreen500"
      },
      "gradientSubtleStop1": {
        "hex": "#ff003d29",
        "token": "DarkColorTokens.colorAlphaGreen500"
      },
      "gradientSubtleStop2": {
        "hex": "#ff002e1b",
        "token": "DarkColorTokens.colorAlphaGreen400"
      },
      "gradientSubtleStop3": {
        "hex": "#ff002412",
        "token": "DarkColorTokens.colorAlphaGreen300"
      },
      "gradientSubtleStop4": {
        "hex": "#ff001f0e",
        "token": "DarkColorTokens.colorAlphaGreen200"
      },
      "gradientSubtleStop5": {
        "hex": "#ff001f0c",
        "token": "DarkColorTokens.colorAlphaGreen100"
      },
      "gradientSubtleStop6": {
        "hex": "#00000000",
        "token": "DarkColorTokens.colorTransparent"
      },
      "iconAccentPrimary": {
        "hex": "#129a78",
        "token": "DarkColorTokens.colorGreen900"
      },
      "iconAccentTertiary": {
        "hex": "#007a62",
        "token": "DarkColorTokens.colorGreen800"
      },
      "textActionAccent": {
        "hex": "#129a78",
        "token": "DarkColorTokens.colorGreen900"
      },
      "textBadgeAccent": {
        "hex": "#1fc090",
        "token": "DarkColorTokens.colorGreen1100"
      }
    }
  },
  "launchOrder": [
    "stoa",
    "github-dark-colorblind",
    "catppuccin-mocha",
    "one-dark-pro"
  ],
  "rejected": [
    {
      "theme": "catppuccin-mocha",
      "swatch": "green",
      "mode": "light",
      "value": "#40a02b",
      "accentVsCanvas": 2.96,
      "gate": 3.0,
      "reason": "Latte green reaches only 2.96:1 on #eff1f5. Not offered in light; full side kept in dark."
    },
    {
      "theme": "catppuccin-mocha",
      "swatch": "yellow",
      "mode": "light",
      "value": "#df8e1d",
      "accentVsCanvas": 2.31,
      "gate": 3.0,
      "reason": "Latte yellow reaches 2.31:1 on #eff1f5. Not offered in light."
    },
    {
      "theme": "catppuccin-mocha",
      "swatch": "pink",
      "mode": "light",
      "value": "#ea76cb",
      "accentVsCanvas": 2.34,
      "gate": 3.0,
      "reason": "Latte pink reaches 2.34:1 on #eff1f5. Not offered in light."
    },
    {
      "theme": "github-dark-colorblind",
      "swatch": "yellow",
      "mode": "light",
      "value": "#4d2d00",
      "accentVsCanvas": 12.6,
      "gate": 3.0,
      "reason": "Passes contrast but is Primer's brown-leaning ansiYellow; reads as brown, not yellow, at 16dp. Substituted #9a6700 (the value Primer's light theme uses for attention/warning foreground; same amber hue, accent register, 4.87:1)."
    },
    {
      "theme": "stoa",
      "swatch": "green",
      "mode": "light",
      "value": "#0bc491",
      "accentVsCanvas": 2.15,
      "gate": 3.0,
      "reason": "Compound Green700 is the display/hover step, not the accent step. Accent stays Green900 #007a61 (5.31:1); Green700 is pinned in borderAccentSubtle/gradientActionStop2 where it belongs."
    },
    {
      "theme": "stoa",
      "swatch": "blue|orange|purple|lime|red|yellow|pink|cyan|fuchsia",
      "mode": "both",
      "value": null,
      "accentVsCanvas": null,
      "gate": null,
      "reason": "Compound ships 11 accent ramps and they are available, but a stoa swatch set beyond green would require pinning ~22 ramp fields x 2 modes per hue and would put non-green accents on the default install's identity theme. Deferred to v2; see prose."
    }
  ],
  "sources": {
    "fetchedOn": "2026-10-21",
    "marketplaceApi": "https://superset.sh/marketplace/themes/<id>.json",
    "note": "Marketplace carries the dark halves only (light twins 404 there, per spec correction 3). Light halves are curated from each upstream project's own published palette at build time.",
    "logoMaster": "design/stoa-logo-final.svg (gradient #39c76d -> #09664d; structure cream #f6f3ef; disc cream #ece7df)"
  }
}
```
