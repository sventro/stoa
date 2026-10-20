# Stoa Theme Licences

Bundled themes ship offline at build time (amendments 4 and 5); the app never fetches a theme at runtime. The Superset marketplace (https://superset.sh/marketplace) states no licence position anywhere — its pages and JSON carry only the author. Each theme's upstream licence is verified against its own source and recorded below.

| Theme | Author | Source | Upstream licence | Local modifications |
|---|---|---|---|---|
| stoa | Element | local — Compound v10.2.3 (identity mapping) | n/a (in-app default) | none — identity mapping, bit-exact to compoundColors |
| github-dark-colorblind | GitHub (primer/github-vscode-theme) | superset.sh marketplace + primer/github-vscode-theme | MIT | on-primary foreground re-paired to clear 4.5:1 (marketplace ships #ffffff on #2f81f7 = 3.75:1); light twin derived from Primer classic scale |
| catppuccin-mocha | Catppuccin | superset.sh marketplace + catppuccin/palette v1.8.0 | MIT | none — surfaces carried verbatim |
| one-dark-pro | Atom | superset.sh marketplace + atom/one-light-syntax | MIT | light on-primary foreground re-paired (white on #4078f2 = 4.05:1); light surfaces derived from atom/one-light-ui level colours |

Excluded by owner ruling: **Ember** (authored by Superset Inc.; terms not stated on the marketplace) and **Atlas** (individual author Baris Can Sayin; no stated licence). The launch set is four themes.

## Source archive

Every input is archived under `scripts/stoa-themes/sources/` with its source URL, upstream commit, and SHA-256 recorded in `SOURCES.json`.

- **github-dark-colorblind** — https://superset.sh/marketplace/themes/github-dark-colorblind.json (commit `—`)
  - `github-dark-colorblind.json` sha256 `51fac5f3abe32f9a03c84ba68b950d7892714ad8eb857a82ac183b337665d79e`
- **catppuccin-mocha** — https://superset.sh/marketplace/themes/catppuccin-mocha.json (commit `—`)
  - `catppuccin-mocha.json` sha256 `e25804e5f1959baa275a433d8c2d7dba2f3c9ad30a4fe6596726f0677da0c63f`
- **one-dark-pro** — https://superset.sh/marketplace/themes/one-dark-pro.json (commit `—`)
  - `one-dark-pro.json` sha256 `d114e3b57d58a6b7af1073821c4c2c361d123f6c537aee87311260b6b0751119`
- **github-light** — primer/github-vscode-theme (commit `cd78e5e4e7bcf132a6f428ae0f32264bb1b729cf`)
  - `primer-github-light-colors.json` sha256 `f382edbf5c1707fc21417829fe948ec4d83d1e349fd429ed61b5ed93d1a6f3d4`
  - `primer-theme.js` sha256 `cd05f41e762657a98896d04c2ee8f18c0acffe9d56fa0624c34e5d07d9a1a0fc`
- **catppuccin-latte** — catppuccin/palette (commit `07d02aa110ef9eb7e7427afca5c73ba9cf7f8ebd`)
  - `catppuccin-palette.json` sha256 `4bc114bb6b3c9a9c9e156564aa84625aef32c5da514d9dd431cf1fcad433a05f`
- **one-light** — atom/one-light-syntax (commit `d84579027410c576086dfca14d934c4bd74b0438`)
  - `one-light-colors.less` sha256 `f22d02919b3986ed73484eb6d6ae706a7d8781244ce71c3a85194d50118b9937`
- **one-light-ui** — atom/one-light-ui (commit `a27bce35088ecd323e44f5c2510bcf2d4e9efcf8`)
  - `one-light-ui-custom.less` sha256 `e80776b88f64f8217f2167059fcd6b903e184b1b27238d2eb744030586a4bc8f`
  - `one-light-ui-variables.less` sha256 `a86f4f5a9ea8f723b90a9ad4a890c9204026d5deb4b7dda8878e801531103baf`

