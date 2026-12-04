# Contributing

Thanks for helping. Volumetra is a portfolio project by [danielyatacoblas](https://github.com/danielyatacoblas); issues and pull requests are welcome.

## Branches (gitflow)

| Branch | Purpose | Merges into |
|---|---|---|
| `main` | Released code; every merge is tagged `vX.Y.Z` | — |
| `staging` | Release candidate, tested on devices | `main` |
| `develop` | Integration of finished work | `staging` |
| `feature/*`, `fix/*`, `chore/*`, `docs/*` | One change each, from `develop` | `develop` |
| `hotfix/*` | Urgent fix, from `main` | `main`, `staging`, `develop` |

Every change enters through a pull request with green CI. Feature branches stay on the remote as history.

## Before opening a PR

```bash
./gradlew ciCheck          # ktlint + lint + unit tests + assembleDebug
./gradlew ktlintFormat     # fixes most style issues
```

- Keep geometry, decoding and policies as **pure Kotlin** with unit tests (`:core:spatial`, `:core:imaging`, decoders, governor).
- Platform code (ARCore, CameraX, PowerManager, LiteRT) stays behind an interface with a fake.
- The app has **no network permission**. The build fails if a merged manifest declares `INTERNET`.
- No AGPL models (e.g. Ultralytics). Add any new model to the license table in the README and the About screen.
- UI changes: screenshots in dark and light themes.

## Commits

Short imperative subject (≤ 72 chars), body with the *why*. Examples: `Add ticket PDF export`, `Fix R8 stripping WorkManager database`.

## Versioning

[SemVer](https://semver.org) and [Keep a Changelog](https://keepachangelog.com). Update `CHANGELOG.md` under *Unreleased* in your PR.
