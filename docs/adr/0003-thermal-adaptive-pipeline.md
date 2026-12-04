# ADR 0003 — Thermal-adaptive frame pipeline

- **Status:** accepted
- **Date:** 2026-12-03

## Context

Continuous camera + inference heats phones; once the OS throttles, latency becomes erratic. Android exposes thermal status (API 29), a headroom forecast (API 30) and per-status headroom thresholds (API 35), plus ADPF hint sessions (API 31).

## Decision

- `ThermalGovernor` maps the **effective status** = max(status, status implied by the 10 s headroom forecast) to a `PipelinePolicy`: input size, inference every N frames, target FPS, analysis resolution, model tier, `preferPowerEfficiency`, pause.
- **Hysteresis:** escalate immediately; de-escalate one level at a time after 10 s at the lower level.
- Below API 35 the thresholds are our assumption (0.70 / 0.85 / 0.95 / 1.0) until real sessions say otherwise.
- **Backpressure by dropping:** `STRATEGY_KEEP_ONLY_LATEST`, one-slot `DROP_OLDEST` flows and `conflate()`; frames are never queued.
- ADPF hint session for the analysis threads; every stage traced (`vol:*`) and timed (p50/p95); session CSV for 10-minute runs.

## Consequences

- The UI shows Normal / Saver / Critical and what was lowered.
- Policy values are initial and must be tuned with device data (README per-SoC table).
