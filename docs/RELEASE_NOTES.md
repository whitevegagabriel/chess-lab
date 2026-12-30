# Release notes

## Purpose

Write for someone deciding whether to update Chess Lab. Describe what changed in their experience and what they need to know before installing. Keep the notes useful on GitHub's release page, where assets and the full commit comparison are already available.

## Scope

- Compare the intended tag with the previous published versioned release. Exclude the rolling nightly tag.
- Read the relevant changes and group related commits into one outcome. Verify claims against the implementation or tests when commit titles are ambiguous.
- Lead with changes players notice. Include developer work when it materially affects reliability, compatibility, or contributors.
- Mention breaking changes, migrations, security fixes, and installation requirements prominently when relevant.
- Omit routine chores, individual commits, and internal refactors with no meaningful effect on readers.
- Never claim a feature, fix, platform, or signed artifact that the release does not contain.

## Format and voice

- Use a short introduction only when it adds useful context.
- Group bullets under a few descriptive headings such as Analysis, Web, and Development. Omit empty sections.
- Aim for roughly 5–10 concise bullets for a release of this size. Use fewer for small fixes.
- Start bullets with clear verbs. Describe outcomes in plain language and use the product's existing terminology.
- Keep download and signing instructions near the end. Link the full comparison for detailed history.
- Avoid promotional language, repetitive headings, and raw commit-message dumps.

## Example

The following illustrates the level of detail for version 1.0.5. Adapt the headings and content to the actual release.

### Analysis

- Improved explanations for recaptures, queen trades, and forks.
- Added Resume to return to the game after exploring a variation.
- Aligned the analysis and game boards.

### Web

- Fixed PGN pasting and parsing.
- Improved font rendering and browser compatibility.

### Development

- Added Android and web end-to-end tests.
- Standardized version information across platforms.

### Downloads

Android packages are unsigned. Sign the APK for direct installation or the AAB with a Play upload key for Google Play.

### Changes

[Full comparison](https://github.com/whitevegagabriel/chess-lab/compare/v1.0.4...v1.0.5)

## Release review

1. Check the previous and current tags and review the actual changes.
2. Draft the notes and verify each claim, including the signing status of the assets.
3. Review the draft with the maintainer before publishing.
4. Preserve manually curated notes on existing versioned releases. The nightly workflow may refresh its generated status notes.
