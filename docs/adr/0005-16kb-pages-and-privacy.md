# ADR 0005 — 16 KB page size, arm64 release and no network

- **Status:** accepted
- **Date:** 2026-12-03

## Context

Google Play requires apps targeting Android 15+ to support 16 KB memory pages; native libraries must be aligned. NPU runtimes are arm64-only. The app processes camera frames of people's goods and premises.

## Decision

- `useLegacyPackaging = false`; every `.so` is stored uncompressed and 16 KB-aligned. `tools/check_16kb.py` checks ELF `p_align ≥ 16384` and the zip data offset of every library in the release APK.
- Release ships **arm64-v8a only**; debug adds x86_64 for the emulator.
- **No `INTERNET` permission:** a Gradle check fails the build if any merged manifest declares it. Fonts come through Google Play Services; exports go through the share sheet (FileProvider).
- R8 keep rules for LiteRT, ARCore and WorkManager's Room database (pulled in by LiteRT's delivery library).

## Consequences

- The release APK passes the 16 KB check (LiteRT, ARCore, CameraX, Compose libraries).
- Privacy is enforced by the build, not by convention.
