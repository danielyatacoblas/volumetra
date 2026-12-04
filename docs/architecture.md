# Architecture

Volumetra is a multi-module Android app. Logic that decides centimetres and policies is **pure Kotlin** and unit-tested on the JVM; platform code (ARCore, CameraX, LiteRT, PowerManager) sits behind interfaces with fakes.

## Modules

```mermaid
flowchart TB
  app[":app<br/>navigation · DI · onboarding · demo"]
  measure[":feature:measure<br/>MeasurePipeline · manual corners · ID-1 card"]
  history[":feature:history<br/>store · CSV · ticket"]
  debug[":feature:debug-overlay"]
  ds[":core:designsystem<br/>tokens · components"]
  frames[":core:frames<br/>ARCore · CameraX · IMU"]
  inference[":core:inference<br/>LiteRT · chain · decoders"]
  perf[":core:perf<br/>timers · thermal · ADPF"]
  imaging[":core:imaging<br/>YUV · letterbox (JVM)"]
  spatial[":core:spatial<br/>geometry (JVM)"]
  fixtures[":testing:fixtures<br/>synthetic scenes (JVM)"]
  bench[":benchmark<br/>Macrobenchmark"]

  app --> measure & history & debug & ds & fixtures
  measure --> frames & inference & perf & spatial & debug & ds
  history --> spatial & ds
  debug --> perf & inference & ds
  frames --> imaging & spatial
  inference --> imaging
  fixtures --> spatial
  bench -.-> app
```

Rules: features depend on core, never on each other except `debug-overlay` (a UI component); core modules do not depend on features; JVM modules (`spatial`, `imaging`, `fixtures`) have no Android dependency.

## Frame pipeline

```mermaid
sequenceDiagram
  participant S as FrameSource (ARCore / CameraX / Synthetic)
  participant P as MeasurePipeline (1 thread)
  participant E as InferenceEngine
  participant G as Geometry (:core:spatial)
  participant UI as Compose
  S->>P: CameraFrame (one slot, drop oldest)
  Note over P: conflate(): busy → drop, never queue
  alt every N frames (governor)
    P->>P: YUV→RGB, letterbox
    P->>E: detect()
    E-->>P: detections → most central box
  end
  P->>G: ROI depth → points → ground → cluster → prism
  G-->>P: BoxMeasurement
  P->>UI: StateFlow<MeasureUiState>
```

Each stage is wrapped in `Trace.beginSection("vol:<stage>")` and recorded in a p50/p95 histogram. Platform `Image`s are copied into arrays and closed immediately.

## Swappable inference

`InferenceEngine` (`warmup`, `detect`, `activeAccelerator`, `attempts`) is the only contract the pipeline knows. `LiteRtEngine.Factory` builds it through `AcceleratorChain` (NPU → GPU → CPU); `FakeInferenceEngine` powers tests and the demo; `EngineHolder` rebuilds the engine when the forced accelerator or the model tier (governor) changes. An ONNX Runtime engine can be added without touching the pipeline. See [ADR 0002](adr/0002-npu-gpu-cpu-chain.md).

## Dependency injection

Manual DI: `AppContainer` (one per process) owns the history store, preferences, thermal monitor, hint-session manager and engine factory; `MeasureViewModel` wires one session. No DI framework: the graph is small and explicit, and every dependency is a constructor parameter, which keeps unit tests free of Android.

## Error handling

| Failure | Handling |
|---|---|
| NPU/GPU missing or model fails to compile | Recorded as a failed attempt; next accelerator; HUD shows the chain |
| Model not installed | `EngineHolder` returns null; pipeline measures the object under the reticle with depth only |
| No depth / not tracking / no ground | `Guidance` message on screen (move the phone, include the floor, come closer) |
| ARCore missing / not installed | Device check offers install or falls back to CameraX + ID-1 card |
| Thermal CRITICAL | Inference paused, last measurement frozen, warning |
| Corrupt history line | Skipped by `RecordCodec`; file rewritten atomically on delete |
| Release shrinking | R8 keep rules for LiteRT, ARCore, WorkManager/Room ([ADR 0005](adr/0005-16kb-pages-and-privacy.md)) |

## Testing pyramid

```mermaid
flowchart TB
  M["Macrobenchmark · real device only<br/>startup, 60 s measuring, TraceSectionMetric"]
  I["Instrumented · emulator<br/>Compose E2E (onboarding, demo → ticket, HUD, history),<br/>real thermal monitor / ADPF / file store, LiteRT chain"]
  U["Unit · JVM (370+)<br/>geometry on ray-cast scenes, RANSAC, min-area rect, homography, IMU,<br/>YUV, letterbox, NMS, decoders, accelerator chain, governor, pipeline, CSV, formatting"]
  M --- I --- U
```

Checks before merging: `./gradlew ciCheck` (ktlint, Android lint, unit tests, assembleDebug) runs in GitHub Actions on every PR and on `develop`, `staging` and `main`.

## Decisions

- [ADR 0001 — ARCore Depth + IMU, CameraX fallback](adr/0001-arcore-depth-imu.md)
- [ADR 0002 — NPU → GPU → CPU chain](adr/0002-npu-gpu-cpu-chain.md)
- [ADR 0003 — Thermal-adaptive pipeline](adr/0003-thermal-adaptive-pipeline.md)
- [ADR 0004 — Model and license policy](adr/0004-model-and-license.md)
- [ADR 0005 — 16 KB pages, arm64, no network](adr/0005-16kb-pages-and-privacy.md)
- [ADR 0006 — Dark camera surface](adr/0006-dark-camera-surface.md)
