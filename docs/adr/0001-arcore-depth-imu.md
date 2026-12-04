# ADR 0001 — ARCore Depth + IMU for 3D measurement, CameraX as fallback

- **Status:** accepted
- **Date:** 2026-12-03

## Context

Volumetric weight needs three dimensions with ~1 cm accuracy at 0.5–1.5 m. A 2D detector alone cannot give metric size: it needs scale and a ground reference. Phones differ: some have ARCore with the Depth API (software depth-from-motion, fused with a ToF sensor when present), some only ARCore planes, some no ARCore at all.

## Decision

- **ARCore owns the camera** in AR modes: each `Frame` gives the CPU image, the camera pose in a gravity-aligned world (+Y up), intrinsics and **Raw Depth + confidence** aligned with that image. No separate camera stream to synchronise.
- **Measurement is geometric**, not learned: depth pixels → world points → RANSAC ground plane (lowest horizontal plane with support) → points above it → connected cluster from the seed → height percentile + robust minimum-area rectangle → median stabilizer.
- **IMU** gives gravity (fused `GAME_ROTATION_VECTOR`, or our complementary filter on accel + gyro) for the no-AR path and to guide the user.
- **Fallbacks:** ARCore without Depth → manual corners on the tracked plane (ray–plane intersections). No ARCore → CameraX `ImageAnalysis` + an ID-1 card (85.60 × 53.98 mm) on the same face, solved with a 4-point homography.
- All sources sit behind `FrameSource`; the pipeline only sees `CameraFrame`.

## Consequences

- Geometry is pure Kotlin, unit-tested with ray-cast synthetic scenes (noise, dropout, rotations); accuracy regressions show up without a phone.
- Depth needs the user to move the phone a little; the UI guides it. Accuracy on real boxes is still to be measured (README table).
- ARCore and CameraX are never open at the same time.
