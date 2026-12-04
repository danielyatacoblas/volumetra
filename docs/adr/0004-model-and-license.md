# ADR 0004 — Detector model and license policy

- **Status:** accepted
- **Date:** 2026-12-03

## Context

Many popular detectors are trained with Ultralytics code, whose models are AGPL-3.0 by default; shipping them would force the whole app under AGPL or a commercial license.

## Decision

- **EfficientDet-Lite0 int8** (MediaPipe / LiteRT community), **Apache-2.0** per its model card (checked 2026-12-03), 320×320, SSD outputs with post-processing in the graph. Size 4,602,795 bytes; SHA-256 recorded in the README.
- The weights are **not committed**: `tools/download_model.ps1` downloads them from the official model card URL and verifies the size.
- The detector only **localizes** the box (ROI for depth). COCO has no "box" class, so without retraining the app measures what is under the reticle. Retraining on our own box photos is on the roadmap.
- No Ultralytics / AGPL models. Every model, dataset and font is listed with its license in the README and in the About screen.

## Consequences

- Release builds made after running the script include the model; CI builds do not need it (tests use fakes).
