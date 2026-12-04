# ADR 0006 — The camera view always uses the dark palette

- **Status:** accepted
- **Date:** 2026-12-04

## Context

Version 0.2.0 adds a light theme and a System / Light / Dark setting. Most screens (home, history, ticket, settings) are plain content and switch palettes without trouble. The measure screen is different: its HUD chips, glass result panel, debug overlay and the lime prism with its dimension tags are all drawn over a live camera feed whose brightness, color and texture the app does not control.

## Decision

- The measure screen (`MeasureScreen`, its `MeasureOverlay` and the `DebugOverlay`) is wrapped in `VolumetraDarkSurface`, which provides `DarkColors` and the dark Material scheme regardless of the chosen theme mode.
- While the camera route is on screen the activity also keeps light status and navigation bar icons.
- Every other screen follows the user's theme mode.

## Rationale

- **Contrast over unpredictable imagery.** A camera frame can be anything from a white wall to a brown box in a dark warehouse. Dark translucent panels plus top and bottom scrims give a known, dark backdrop for text; a light panel over a bright scene would wash out, and over a dark scene it would glare.
- **Glass panels were designed for dark.** `GlassPanel` and `HudChip` rely on a dark tint with a faint light highlight to read as glass over the feed. A white glass variant over a live image loses the edge and the depth cue.
- **Lime measurements need a dark ground.** The prism, vertex dots, reticle and L / A / H tags use the electric lime `#C6FF3D`. It reaches about 15:1 on graphite but fails as text on white; the light theme's olive-lime `accent` would in turn disappear against dark scenes. A single dark surface keeps one, verified lime.
- **Glare and battery.** The tool is used in warehouses, on counters and outdoors. A dark UI over the viewfinder limits glare around the subject and does not compete with it for attention; on OLED panels the dark chrome also draws less power during long measuring sessions.
- **Consistency with camera apps.** System camera, scanning and AR apps keep a dark viewfinder in both system themes; users expect the same here.

## Consequences

- The palette changes when navigating between a light screen and the camera; the navigation cross-fade covers it.
- Components used on the measure screen only need to pass contrast checks against the dark palette, which `ThemeContrastTest` already covers.
- If a future screen overlays the camera (for example a reference-card guide), it must also be wrapped in `VolumetraDarkSurface`.
