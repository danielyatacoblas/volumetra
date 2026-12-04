<div align="center">

# Volumetra

**Measure a parcel with your phone in seconds: length × width × height, volume and volumetric weight. On-device, no tape measure, no cloud.**

[![CI](https://github.com/danielyatacoblas/volumetra/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/danielyatacoblas/volumetra/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/danielyatacoblas/volumetra?color=C6FF3D&labelColor=101214)](https://github.com/danielyatacoblas/volumetra/releases/latest)
[![License: MIT](https://img.shields.io/badge/license-MIT-C6FF3D?labelColor=101214)](LICENSE)
![Android 12+](https://img.shields.io/badge/Android-12%2B-C6FF3D?labelColor=101214&logo=android)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-C6FF3D?labelColor=101214&logo=kotlin)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-C6FF3D?labelColor=101214)

<a href="https://github.com/danielyatacoblas/volumetra/releases/latest/download/volumetra.apk"><img src="https://img.shields.io/badge/Download%20APK-latest-C6FF3D?style=for-the-badge&labelColor=101214&logo=android" alt="Download APK" height="44"></a>

<img src="docs/showcase.png" alt="Volumetra screens: onboarding, home, measure, debug HUD, ticket, history" width="100%">

<img src="docs/demo.gif" alt="Volumetra demo: measuring a parcel in demo mode" width="280">

</div>

## Scan to install

<img src="docs/qr-download.png" alt="QR code to the latest APK" width="180">

Points to `https://github.com/danielyatacoblas/volumetra/releases/latest/download/volumetra.apk`, so it always downloads the newest release. Android 12+ (arm64). Full video: [`docs/demo.mp4`](docs/demo.mp4).

## The problem

Couriers bill the **greater of actual weight and volumetric weight** (L × W × H ÷ a divisor such as 5000). Today that means a tape measure, three readings, a calculator and a spreadsheet:

- **Slow:** 30–60 s per parcel at a counter or loading dock.
- **Costly mistakes:** one centimetre wrong on each side of a 40 × 30 × 20 cm box changes its volumetric weight by ~0.5 kg (4.80 → 5.34 kg at ÷5000), enough to move it to another rate band. Under-billing loses margin; over-billing loses customers.
- **No trace:** handwritten numbers cannot be audited when a carrier disputes a charge.

## Purpose and objective

- **Purpose:** make volumetric weight a two-second, auditable step on any mid-range Android phone, without new hardware.
- **Objective (v1):** ≤ 1 cm or ≤ 5 % error against a tape measure at 0.5–1.5 m, a stable result in under 3 s, and no thermal throttling in a 10-minute session.
- **Engineering goal:** show a production-grade on-device vision stack: depth geometry, NPU/GPU/CPU inference with honest fallback, and a pipeline that adapts to device temperature.

## The solution

1. **Detect** the box with an on-device model (LiteRT, NPU → GPU → CPU; the HUD shows which one really runs).
2. **Measure** it in 3D: ARCore raw depth → world point cloud → RANSAC ground plane → box cluster → robust minimum-area rectangle → oriented prism, stabilised with a median filter. The IMU gives gravity when depth is weak.
3. **Fall back** gracefully: no Depth → tap the base corners on a frozen AR frame; no ARCore → two photos with an ID-1 card (85.60 × 53.98 mm) as scale.
4. **Record** it: history with photo, dimensions, volumetric weight (÷4000 / ÷5000 / ÷6000), a receipt-style ticket, CSV export through the share sheet.
5. **Stay cool:** a thermal governor lowers FPS, input size and model before the phone throttles, and says so on screen.

Everything runs on the phone. The build fails if any merged manifest asks for the `INTERNET` permission.

## Who it is for

| Customer | Use |
|---|---|
| Courier counters and last-mile hubs | Quote and label parcels at drop-off |
| Warehouses / 3PL | Check carrier invoices against measured boxes |
| Online shops | Pick the right box and pre-calculate shipping before printing the label |

## Features

- **3D measurement:** raw depth → world point cloud → RANSAC ground plane → box cluster → robust minimum-area rectangle → oriented prism, with a median stabilizer before "stable" (`core/spatial`, `feature/measure`).
- **AR overlay:** lime prism with vertices and dimension tags on the visible edges; volume chip with ÷4000 / ÷5000 / ÷6000 divisors.
- **On-device detection:** LiteRT `CompiledModel` with an NPU → GPU → CPU chain and the real accelerator on screen (`core/inference`).
- **Fallbacks:** manual corners on a frozen AR frame without Depth; two photos with an ID-1 card as scale without ARCore.
- **Thermal-aware HUD:** Normal / Saver / Critical chip with what was lowered (FPS, resolution, model, paused) (`core/perf`).
- **Debug overlay:** FPS, dropped frames, p50/p95 per stage, accelerator chain, thermal headroom, forced accelerator, session CSV (`feature/debug-overlay`).
- **History and ticket:** parcels with photo and export status, totals, receipt-style ticket, CSV export (`feature/history`).
- **Light, dark or system theme:** settings screen, animated transition, AA-tested tokens (`core/designsystem`).
- **English and Spanish:** every string in resources, numbers and dates in the UI locale, and a per-app language choice in Settings (Android 13+).
- **Accessibility:** TalkBack labels, one spoken readout per measurement with a live announcement when it is stable, headings, 48 dp touch targets, large-font layouts and reduced motion ([docs/accessibility.md](docs/accessibility.md)).
- **PDF ticket:** share a one-page, receipt-sized PDF of the ticket with photo, dimensions and volumetric weight per divisor (`PdfDocument`, no extra library or permission).
- **Demo mode:** a ray-traced parcel with noisy synthetic depth runs through the same pipeline, on any phone (`testing/fixtures`).

## Light and dark themes

<img src="docs/themes.png" alt="Home, History, Ticket and Settings in dark (top) and light (bottom)" width="100%">

**Settings → Tema:** System (default), Light or Dark; the choice is saved and the palette animates over 300 ms. Every text and accent token passes WCAG AA in both themes (unit-tested). The camera view keeps the dark palette on purpose: glass panels and lime readouts must stay legible over any live image ([ADR 0006](docs/adr/0006-dark-camera-surface.md)).

## Languages, accessibility and PDF ticket (v0.3.0)

| English UI | Share the ticket as PDF | Language setting |
|---|---|---|
| <img src="docs/screenshots/v0.3/home-en.png" width="220"> | <img src="docs/screenshots/v0.3/ticket-pdf.png" width="220"> | <img src="docs/screenshots/v0.3/settings-language.png" width="220"> |

Sample output: [`docs/ticket-sample.pdf`](docs/ticket-sample.pdf) (demo data). Accessibility notes and how to test with TalkBack: [`docs/accessibility.md`](docs/accessibility.md).

## Value proposition and business model

> **Proposal, not a running business.** Nothing below has been validated with paying customers.

- **Value:** seconds instead of minutes per parcel; a photo-backed record for every disputed charge; no hardware (dimensioners and scanning tunnels cost far more than a phone); private by design, so it can run in regulated warehouses.
- **Possible model:**
  - **Free app** for single users (this repository, MIT).
  - **Team plan** (per device per month): shared history, carrier rate tables, export to WMS/ERP.
  - **Integration services:** custom export formats, SDK for courier apps, retraining the detector on a customer's own packaging.
- **To validate first:** accuracy on ~30 real boxes, time saved per parcel at a real counter, and willingness to pay.

## Architecture and practices

Multi-module Kotlin, Jetpack Compose, unidirectional data flow with `StateFlow`, manual DI (`AppContainer`), geometry as pure Kotlin so it is unit-tested on the JVM.

- 📐 [Architecture overview](docs/architecture.md): module graph, frame pipeline sequence, error handling, testing pyramid.
- 🧭 Architecture Decision Records:
  [0001 ARCore Depth + IMU](docs/adr/0001-arcore-depth-imu.md) ·
  [0002 NPU → GPU → CPU chain](docs/adr/0002-npu-gpu-cpu-chain.md) ·
  [0003 Thermal-adaptive pipeline](docs/adr/0003-thermal-adaptive-pipeline.md) ·
  [0004 Model and license](docs/adr/0004-model-and-license.md) ·
  [0005 16 KB pages and privacy](docs/adr/0005-16kb-pages-and-privacy.md) ·
  [0006 Dark camera surface](docs/adr/0006-dark-camera-surface.md)
- 📝 [Changelog](CHANGELOG.md) (Keep a Changelog, SemVer) · [Contributing](CONTRIBUTING.md)

```mermaid
flowchart LR
  subgraph Capture[":core:frames"]
    AR[ArCoreFrameSource<br/>image + pose + raw depth] --> FS((FrameSource))
    CX[CameraXFrameSource<br/>KEEP_ONLY_LATEST] --> FS
    SY[SyntheticFrameSource<br/>demo / tests] --> FS
    IMU[ImuGravitySensor]
  end
  FS -->|conflate, 1 thread| PIPE[MeasurePipeline<br/>:feature:measure]
  PIPE --> PRE[":core:imaging<br/>YUV→RGB, letterbox"]
  PRE --> INF[":core:inference<br/>LiteRtEngine"]
  INF --> NPU[NPU] -. fails .-> GPU[GPU] -. fails .-> CPU[CPU]
  PIPE --> SP[":core:spatial<br/>plane → cluster → min-area rect → prism"]
  IMU --> SP
  SP --> ST[StateFlow&lt;MeasureUiState&gt;]
  ST --> UI["Compose UI<br/>:core:designsystem"]
  TH[":core:perf<br/>ThermalGovernor + ADPF"] -->|FPS, resolution, model, pause| PIPE
  UI --> HIST[":feature:history<br/>history · ticket · CSV"]
```

| Module | Kind | Responsibility |
|---|---|---|
| `:app` | Android app | Navigation, manual DI, permissions, onboarding, home/device check, demo mode, about/licenses |
| `:core:designsystem` | Android lib | Tokens, typography, theme and components |
| `:core:frames` | Android lib | `FrameSource` + ARCore (raw depth), CameraX, IMU, device capabilities |
| `:core:imaging` | Pure Kotlin/JVM | YUV_420_888 → ARGB, rotation, letterbox with reused buffers |
| `:core:inference` | Android lib | `InferenceEngine`, `AcceleratorChain`, `LiteRtEngine` (`CompiledModel`), SSD / YOLOX decoders, NMS |
| `:core:spatial` | Pure Kotlin/JVM | Poses, unprojection, RANSAC, min-area rectangle, box measurer, homography, IMU math, volumetric weight |
| `:core:perf` | Android lib | Stage timers, p50/p95, FPS, thermal monitor + governor, ADPF hint sessions, session CSV |
| `:feature:measure` | Android lib | `MeasurePipeline`, manual corners, reference-card flow, measure screen and overlay |
| `:feature:history` | Android lib | History store (versioned TSV), CSV export, history and ticket screens |
| `:feature:debug-overlay` | Android lib | Performance HUD and accelerator selector |
| `:testing:fixtures` | Pure Kotlin/JVM | Ray-cast synthetic scenes: depth maps of boxes on a floor, with noise and dropout |
| `:benchmark` | Macrobenchmark | Cold startup; 60 s measuring with `TraceSectionMetric` per stage |

**Practices:** frames are dropped, never queued (one-slot `DROP_OLDEST` flow); platform `Image`s are copied and closed at once; nothing heavy runs on Main; every stage is traced (`Trace.beginSection("vol:<stage>")`) with p50/p95; R8 with explicit keep rules; 16 KB page alignment checked on every release; Conventional Commits; every change enters through a pull request with CI.

## Repository structure

```text
app/                    Application shell: navigation, DI, onboarding, home, demo mode, about
benchmark/              Macrobenchmarks: cold startup, 60 s measuring with per-stage traces
core/designsystem/      Tokens, typography, theme and Compose components
core/frames/            FrameSource: ARCore (raw depth), CameraX, synthetic; IMU; device capabilities
core/imaging/           YUV → RGB, rotation, letterbox (pure Kotlin)
core/inference/         LiteRT engine, accelerator chain, SSD/YOLOX decoders, NMS
core/perf/              Stage timers, percentiles, thermal governor, ADPF hint sessions
core/spatial/           Measuring geometry (pure Kotlin, JVM-tested)
feature/measure/        Measure pipeline, manual corners, reference card, measure screen
feature/history/        History store, ticket, CSV export
feature/debug-overlay/  Performance HUD
testing/fixtures/       Ray-cast synthetic depth scenes for tests and demo
docs/                   Architecture, ADRs, screenshots, demo media
tools/                  Model download, 16 KB check, showcase and demo recording (`record-demo.ps1`)
.github/                CI workflow, PR and issue templates
```

## Branching strategy

| Branch | Purpose | Merges into | Rules |
|---|---|---|---|
| `main` | Released code; every merge is tagged `vX.Y.Z` with a GitHub Release | — | Protected: PR + green CI |
| `staging` | Release candidate: the signed APK is built and checked on devices here | `main` | Protected: PR + green CI |
| `develop` | Integration of finished work | `staging` | PR + CI |
| `feature/*`, `chore/*`, `docs/*` | One unit of work each | `develop` | PR with description and checks |
| `hotfix/*` | Urgent fix from `main` | `main`, then `staging` and `develop` | PR + green CI |

Real history up to v0.3.0 (every merge is a pull request):

```mermaid
gitGraph
   commit id: "Bootstrap Gradle build"
   branch staging
   branch develop
   checkout develop
   branch chore/ci
   commit id: "CI, templates, contributing"
   checkout develop
   merge chore/ci
   checkout develop
   branch feature/measurement-geometry
   commit id: "Plane fit, min-area rect"
   checkout develop
   merge feature/measurement-geometry
   checkout develop
   branch feature/camera-pipeline
   commit id: "CameraX/ARCore frames"
   checkout develop
   merge feature/camera-pipeline
   checkout develop
   branch feature/litert-accelerators
   commit id: "LiteRT NPU/GPU/CPU"
   checkout develop
   merge feature/litert-accelerators
   checkout develop
   branch feature/thermal-adaptive
   commit id: "Thermal governor, ADPF"
   checkout develop
   merge feature/thermal-adaptive
   checkout develop
   branch feature/designsystem
   commit id: "Design system, HUD"
   checkout develop
   merge feature/designsystem
   checkout develop
   branch feature/history-export
   commit id: "History, ticket, CSV"
   checkout develop
   merge feature/history-export
   checkout develop
   branch feature/depth-imu-fusion
   commit id: "Depth + IMU pipeline"
   checkout develop
   merge feature/depth-imu-fusion
   checkout develop
   branch feature/app-shell
   commit id: "App shell, demo, signing"
   checkout develop
   merge feature/app-shell
   checkout develop
   branch docs/readme
   commit id: "README, ADRs, media"
   checkout develop
   merge docs/readme
   checkout develop
   branch fix/about-line-length
   commit id: "Wrap About credit (ktlint)"
   checkout develop
   merge fix/about-line-length
   checkout staging
   merge develop
   checkout main
   merge staging tag: "v0.1.0"
   branch hotfix/v0.1.1
   commit id: "AA contrast for tertiary text"
   checkout main
   merge hotfix/v0.1.1 tag: "v0.1.1"
   checkout staging
   merge hotfix/v0.1.1
   checkout develop
   merge hotfix/v0.1.1
   checkout develop
   branch feature/theming
   commit id: "Light, dark, system themes"
   checkout develop
   merge feature/theming
   checkout develop
   branch chore/release-0.2.0
   commit id: "Changelog 0.2.0"
   checkout develop
   merge chore/release-0.2.0
   checkout staging
   merge develop
   checkout main
   merge staging tag: "v0.2.0"
   checkout develop
   branch feature/i18n
   commit id: "Spanish and English"
   checkout develop
   merge feature/i18n
   checkout develop
   branch feature/accessibility
   commit id: "TalkBack, touch targets, font scale"
   checkout develop
   merge feature/accessibility
   checkout develop
   branch feature/ticket-pdf
   commit id: "Ticket as PDF, share"
   checkout develop
   merge feature/ticket-pdf
   checkout develop
   branch chore/release-0.3.0
   commit id: "Changelog 0.3.0, demo video"
   checkout develop
   merge chore/release-0.3.0
   checkout staging
   merge develop
   checkout main
   merge staging tag: "v0.3.0"
```

## Quality

| Check | How |
|---|---|
| Style | ktlint 1.8 (`android_studio`), `.editorconfig` |
| Static analysis | Android Lint on every module |
| Unit tests (JVM) | Geometry end-to-end on synthetic depth, RANSAC, min-area rectangle, homography, IMU math, YUV, letterbox, NMS, SSD/YOLOX decoding, accelerator chain, percentiles, thermal governor and hysteresis, pipeline backpressure, history codec, CSV, ticket maths |
| Accessibility | TalkBack labels and merged readouts checked by `AccessibilityTest`; 48 dp targets; [docs/accessibility.md](docs/accessibility.md) |
| Instrumented tests | Compose end-to-end flows (onboarding, demo → ticket, HUD, history, settings), PDF generation, real thermal monitor and hint session, LiteRT chain with the real model |
| Benchmarks | Macrobenchmark: cold startup and 60 s of measuring with per-stage trace metrics |
| CI | GitHub Actions on `main`, `staging`, `develop` and every PR: `./gradlew ciCheck` (ktlint + lint + test + assembleDebug) |
| Release | Signed APK, `apksigner verify`, 16 KB alignment (`tools/check_16kb.py`), SHA-256 checksums in every Release |
| Privacy | Build fails if a merged manifest declares `INTERNET` |

## Security and privacy

- **No data leaves the phone.** The app has no `INTERNET` permission and the build fails if any merged manifest adds it. Camera frames, depth, photos and history stay in app storage; CSV leaves only when the user shares it.
- **Fonts** are downloadable Google Fonts fetched by Google Play Services, not by the app.
- **Signing keys** live outside the repository (`volumetra.signingProperties` in the git-ignored `local.properties`); CI builds with the debug key. No secrets in the repository.
- **Supply chain:** the model is downloaded by `tools/download_model.ps1`, which prints its SHA-256 to compare with the value in the license table below; every Release ships `SHA256SUMS.txt`.
- Report vulnerabilities as described in [SECURITY.md](SECURITY.md).

## Results per device / SoC

Only our own measurements go here. Accuracy goal: ≤ 1 cm or ≤ 5 % against a tape measure at 0.5–1.5 m. Synthetic scenes already pass within 1 cm (noise-free) and 1.5 cm (3 mm depth noise + 5 % dropout) in unit tests.

| Device | SoC | Android | Depth | Active accelerator | Infer p50 / p95 (ms) | FPS | Minutes to MODERATE | Mean error (mm) |
|---|---|---|---|---|---|---|---|---|
| Android Emulator (API 37) | — | 17 | No (synthetic demo) | CPU (NPU ✗ no runtime, GPU ✗ software) | not a performance result | — | — | — |
| Snapdragon phone | pending | | | | | | | |
| Pixel (Tensor) | pending | | | | | | | |
| Dimensity phone | pending | | | | | | | |
| Budget phone | pending | | | | | | | |

## Try it

1. On an Android 12+ phone, tap **[Download APK](https://github.com/danielyatacoblas/volumetra/releases/latest/download/volumetra.apk)** or scan the QR above.
2. Open the file and allow installs from that source when Android asks.
3. Tap **See demo** (*Ver demo*) to measure a synthetic parcel without a box; **Measure a box** (*Medir una caja*) uses ARCore when the phone supports it. The UI follows the phone language (English or Spanish); change it in Settings on Android 13+.

Every Release lists `SHA256SUMS.txt`. Check the file before installing:

```powershell
(Get-FileHash .\volumetra.apk -Algorithm SHA256).Hash
```

### Build from source

Requirements: Android Studio with JDK 21+ (tested with the bundled JBR 25), Android SDK platform 37, Gradle 9.5 (wrapper), AGP 9.3.1.

```powershell
pwsh tools/download_model.ps1          # EfficientDet-Lite0 (Apache-2.0) into app/src/main/assets/models/
./gradlew ciCheck                      # ktlint + lint + unit tests + assembleDebug
./gradlew connectedDebugAndroidTest    # instrumented tests on a device or emulator
./gradlew assembleRelease; python -I tools/check_16kb.py app/build/outputs/apk/release/app-release.apk
```

Without the model the app still measures the object under the central reticle with depth only. Release builds are signed with the key named by `volumetra.signingProperties` in `local.properties`; without it they fall back to the debug key. Optional: `volumetra.buildRoot=<folder>` keeps build outputs outside a cloud-synced folder.

## Road to Google Play

Checked against official pages on 2026-12-04.

| Requirement | Cost | Volumetra today | Source |
|---|---|---|---|
| Developer account, one-time registration fee | US$25, once | Not created | [Play Console Help](https://support.google.com/googleplay/android-developer/answer/6112435) |
| Identity verification (personal account: legal name, address, verified email; organization: D-U-N-S number) | Included | Not started | [Play Console Help](https://support.google.com/googleplay/android-developer/answer/13628312) |
| New personal accounts: closed test with at least 12 testers opted in for 14 days in a row before production | 0 | Not started | [Play Console Help](https://support.google.com/googleplay/android-developer/answer/14151465) |
| New apps and updates must target API 36 or higher (since 2025-08-31) | 0 | ✅ targetSdk 37 | [Target API requirements](https://developer.android.com/google/play/requirements/target-sdk) |
| 16 KB page size support for apps targeting 35+ (updates blocked without it from 2027-02-01) | 0 | ✅ checked on every release | [Page sizes](https://developer.android.com/guide/practices/page-sizes) |
| Android App Bundle (AAB) and Play App Signing for new apps | 0 | Needs `bundleRelease` and an upload key | [App bundles](https://developer.android.com/guide/app-bundle) · [App signing](https://developer.android.com/studio/publish/app-signing) |
| Data safety form and a privacy policy URL, even when nothing is collected | 0 (hosting a policy page) | No data leaves the phone; policy page to write | [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469) |
| App content declarations (ads, app access, target audience, content rating) and a support email | 0 | To fill in | [App content](https://support.google.com/googleplay/android-developer/answer/9859455) |
| Android developer verification for sideloaded APKs: enforced from 2026-09-30 only in Brazil, Indonesia, Singapore and Thailand; worldwide in 2027 | US$25 full account, limited account free | Not required yet for this GitHub APK in most countries | [Developer verification](https://developer.android.com/developer-verification) |

[unverified] Whether the camera permission needs an extra Play declaration, and whether a GitHub APK signed with a non-Play key must be registered separately once developer verification goes worldwide in 2027.

## Roadmap

- ✅ **v0.1.0:** MVP. ✅ **v0.1.1:** contrast hotfix. ✅ **v0.2.0:** light, dark and system themes. ✅ **v0.3.0:** Spanish/English, accessibility, shareable PDF ticket.
- **Next:** accuracy table with ~30 real boxes; per-SoC table (Snapdragon NPU, Tensor, Dimensity, a budget phone); real-phone video; retrain the detector on our own box photos.
- **Later:** "space mode" (does this box fit in a trunk or shelf gap?), tap-to-segment for non-box objects, ONNX Runtime + QNN on Snapdragon, per-SoC AOT models, Play release.

### Known limitations

- Accuracy is only validated on synthetic scenes so far; the real-box table above is pending.
- Built for box-shaped parcels; bags and irregular objects are not measured correctly yet.
- The detector is COCO pre-trained, not yet retrained on parcel photos.
- Depth quality depends on the phone; without Depth the manual-corner flow is slower.
- The screenshots and video come from the emulator in demo mode (release build), not from a real phone.
- On Android 12 the in-app language row is hidden; the app follows the system language there.

## Resumen en español

Volumetra mide paquetes con el teléfono: largo × ancho × alto, volumen y peso volumétrico en segundos, sin cinta métrica y sin nube. Está pensada para couriers, almacenes y tiendas online que cobran por peso volumétrico, donde medir a mano es lento y un centímetro mal anotado cambia la tarifa. La app detecta la caja con IA en el teléfono (LiteRT, NPU → GPU → CPU), la mide en 3D con ARCore Depth + IMU, guarda un historial con foto y exporta CSV, y se adapta cuando el equipo se calienta. Sin Depth usa esquinas manuales; sin ARCore, una tarjeta ID-1 como referencia. Todo se procesa en el teléfono y la app no pide permiso de red. **Descarga:** botón "Download APK" arriba o el código QR.

## Licenses and author

Code: [MIT](LICENSE). Models, fonts and libraries keep their own licenses. No Ultralytics models (AGPL-3.0).

| Component | Use | License | Source |
|---|---|---|---|
| EfficientDet-Lite0 int8 | Box detection (COCO pre-trained) | Apache-2.0 | [model card](https://huggingface.co/litert-community/MediaPipe-ObjectDetector-EfficientDet-Lite0), checked 2026-12-03; 4,602,795 bytes, SHA-256 `0720BF247BD76E6594EA28FA9C6F7C5242BE774818997DBBEFFC4DA460C723BB` |
| LiteRT 2.4.1 | Inference (CompiledModel, NPU/GPU/CPU) | Apache-2.0 | Google Maven |
| ARCore SDK 1.57.0 | Pose, planes, Depth | ARCore Additional Terms of Service | Google Maven |
| CameraX 1.7.0, Jetpack Compose, AndroidX | Camera, UI | Apache-2.0 | Google Maven |
| Space Grotesk, Inter Tight | Typography (downloadable Google Fonts) | SIL Open Font License 1.1 | Google Fonts |
| Kotlin, kotlinx.coroutines | Language, concurrency | Apache-2.0 | Maven Central |

Author: **[danielyatacoblas](https://github.com/danielyatacoblas)** · [more projects](https://github.com/danielyatacoblas?tab=repositories)
