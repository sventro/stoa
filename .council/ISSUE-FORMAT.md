# Issue Formatting Standard (Stoa / council projects)

Every GitHub issue in this repo (and the council's issue filings generally) follows this structure. The purpose: a human owner should be able to open any issue and understand WHAT is wrong, WHY it matters, and WHAT fixing it involves, in one read — without knowing internal jargon, finding codes, or session IDs.

## The template

```
## What's wrong
[One or two plain sentences. No jargon, no finding-codes, no file paths
in the opening line. If a non-programmer couldn't nod at this, rewrite it.]

## How it shows up (for bugs)
[What the user would see or what breaks. "Nothing runs this test" counts;
explain what the test protects.]

## Why it matters
[One or two sentences. Severity lives here as a word: High / Medium / Low,
with the consequence named, not just the label.]

## The technical detail
[For implementers: file paths, line numbers, mechanisms, repro steps.
This is the only section allowed to be technical.]

## What fixing it involves
[The shape of the work: what gets added/changed/wired, roughly how big.]

## If relevant
- Discovered: [date, by whom, in what round]
- Related issues: [#n]
- Riders: [anything shipping alongside, per owner rulings]
```

## Rules

1. **Titles are plain sentences.** No finding-codes ("F-A"), no prefix jargon. "The emoji picker screens have no previews" not "F-A + F-B (previews): StoaAvatarPicker composables...".
2. **The opening section carries zero jargon.** Words like "PreviewParam", "gate", "@PreviewsDayNight" belong in the technical section, explained there.
3. **Codes translate or die.** If an audit finding arrives as "F-C (High)", the issue must say what F-C *is* in the first line — the code may appear in the technical section as a cross-reference, never as the reader's first contact.
4. **Severity is a consequence, not a label.** "High: the test that guards the rail's memory pool never runs, so a regression would only surface on your phone" — not "High" alone.
5. **One issue = one thing.** If a finding bundles two unrelated problems (e.g. a missing-preview AND a dead state flag), that's two issues, or an explicit "two parts" structure with each part's what/why stated separately.
6. **Session IDs, round names, and process artifacts** (which council session found it, attack file names) go in a footer line, never the body's flow.

## Applying this retroactively

When this standard lands, issues #6-#9 in this repo get rewritten to match it (bodies edited via `gh issue edit`), with the technical content preserved and the plain-language layer added on top.