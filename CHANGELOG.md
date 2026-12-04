# Changelog

All notable changes to this project are documented here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [0.2.0] - 2026-12-04

Light and dark themes.

### Added
- Light theme next to the dark one: warm off-white background, white surfaces, graphite text. The lime brand color is split into `accent` (text and icons; dark olive-lime on light) and `accentFill` (lime fill on both themes).
- Settings screen (reachable from Home) with a System / Light / Dark theme mode, persisted and applied immediately; status and navigation bar icons follow the theme.
- Animated palette transition (300 ms) when the theme changes.
- WCAG 2.x contrast function in the design system and JVM tests that assert AA (4.5:1 for text, 3:1 for UI) for every text and accent token in both themes.
- ADR 0006: the camera view always uses the dark palette.

### Changed
- Theme tokens moved from the single `VColors` object to an immutable `VolumetraColors` palette provided through `LocalVolumetraColors` and read as `VolumetraTheme.colors`.
- Segmented chips expose radio-button semantics (selected state) to accessibility services and tests.

## [0.1.1] - 2026-12-04

### Fixed
- Tertiary text (timestamps, captions, the About credit) failed WCAG AA: `#5F676E` was 3.26:1 on the graphite background. Raised to `#7E868D` (5.08:1 on background, 4.77:1 on surfaces).

## [0.1.0] - 2026-12-04

First public MVP.

### Added
- 3D box measurement from ARCore Raw Depth: ground plane (RANSAC), cluster, robust minimum-area rectangle, prism, stabilizer; L × W × H, volume and volumetric weight (÷4000 / ÷5000 / ÷6000).
- Fallbacks: manual corners on the AR plane; CameraX + ID-1 card reference (homography); IMU gravity.
- LiteRT `CompiledModel` engine with an NPU → GPU → CPU chain and the real accelerator in the HUD; EfficientDet-Lite0 (Apache-2.0) download script.
- Thermal governor with hysteresis, ADPF hint session, per-stage traces and p50/p95, session CSV.
- History with photos, CSV export, receipt-style ticket; demo mode with a ray-traced parcel.
- Design system module (graphite, glass panels, electric lime, downloadable fonts), onboarding, debug HUD.
- Macrobenchmark module, 16 KB page check, build-time guard against the `INTERNET` permission.
- CI: ktlint, Android lint, unit tests and assembleDebug on every PR.

[Unreleased]: https://github.com/danielyatacoblas/volumetra/compare/v0.2.0...HEAD
[0.2.0]: https://github.com/danielyatacoblas/volumetra/compare/v0.1.1...v0.2.0
[0.1.1]: https://github.com/danielyatacoblas/volumetra/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/danielyatacoblas/volumetra/releases/tag/v0.1.0
