## What

<!-- One or two sentences: what changes and why. -->

## How

<!-- Main design decisions, modules touched. -->

## Checks

- [ ] `./gradlew ciCheck` (ktlint, lint, unit tests, assembleDebug) is green
- [ ] New logic has unit tests (pure Kotlin where possible)
- [ ] No new permission in the merged manifest (the build fails on `INTERNET`)
- [ ] Screenshots for UI changes (dark and light)
- [ ] `CHANGELOG.md` updated under *Unreleased*
