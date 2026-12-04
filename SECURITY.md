# Security policy

## Supported versions

Only the latest release receives fixes.

| Version | Supported |
|---|---|
| Latest release | ✅ |
| Older releases | ❌ |

## Reporting a vulnerability

Please do not open a public issue. Use GitHub's private reporting instead: **Security → Report a vulnerability** on this repository. Include the affected version, the device and Android version, steps to reproduce and the impact.

You can expect a first answer within 7 days. Fixes ship as a `hotfix/*` branch and a patch release.

## Scope

- The Android app and its build scripts in this repository.
- Out of scope: third-party libraries and models (report those upstream), and builds not downloaded from this repository's Releases.

## Design notes

- The app declares no `INTERNET` permission; the build fails if one appears in a merged manifest.
- Release signing keys are never stored in the repository.
- Every Release lists the SHA-256 of its assets in `SHA256SUMS.txt`.
