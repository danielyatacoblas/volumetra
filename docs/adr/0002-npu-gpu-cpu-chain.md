# ADR 0002 — LiteRT CompiledModel with an explicit NPU → GPU → CPU chain

- **Status:** accepted
- **Date:** 2026-12-03

## Context

NNAPI is deprecated since Android 15. LiteRT 2.x `CompiledModel` targets CPU, GPU and NPU through per-vendor runtimes (Qualcomm and MediaTek AOT/JIT, Google Tensor AOT only, no prebuilt Samsung Exynos runtime; arm64 and minSdk 31). LiteRT can silently fall back to CPU, which would hide whether the NPU is really used.

## Decision

- `AcceleratorChain` tries **NPU, then GPU, then CPU** (or a forced accelerator first) and records every attempt with its error.
- Before an NPU/GPU attempt, `LiteRtEngine` checks `Environment.getAvailableAccelerators()`; a missing runtime is a failed step, not a quiet CPU run. (`Options.disableAutoFallbackToCpu()` is test-only API, so it is not used.)
- The HUD shows the accelerator actually compiled for and the chain (`NPU ✗ → GPU ✗ → CPU ✓`); the debug overlay can force one.
- The engine is behind `InferenceEngine`; `FakeInferenceEngine` drives tests and the demo. A second engine (ONNX Runtime + QNN) can plug in later.

## Consequences

- Honest numbers per SoC for the README table.
- The model must compile on each delegate; the demo and the depth-only path keep the app useful when no model is installed.
