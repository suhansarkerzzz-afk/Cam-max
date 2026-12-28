# M5 — Photography Modes

## Implementation order

- [x] M5.1 Self timer: Off / 3s / 5s / 10s; countdown starts before capture.
- [x] M5.1 Burst capture: sequential 1x / 3x / 5x JPEG capture through CameraX ImageCapture.
- [x] M5.2 Camera2 capability inspection for HDR scene mode, Night scene mode, largest JPEG output, 48MP-class output, and close-focus distance.
- [ ] M5.3 Wire capability results into the More Modes UI; unavailable modes must be visibly disabled.
- [ ] M5.4 HDR capture integration and image output validation.
- [ ] M5.5 Night capture integration and low-light quality testing.
- [ ] M5.6 Portrait/bokeh implementation through supported CameraX Extensions or another verified device API.
- [ ] M5.7 Macro implementation and close-focus validation.
- [ ] M5.8 Panorama capture/stitching pipeline; do not label a placeholder as working.
- [ ] M5.9 48MP JPEG capture at a verified sensor output size; inspect saved image dimensions.
- [ ] M5.10 Run build, inspect APK artifact, and test on target phone.

## Capability rules

- Camera2 characteristics are used to discover the active lens capabilities.
- A 48MP mode is offered only when the JPEG output size is at least 40 million pixels; actual saved dimensions must still be checked.
- HDR and Night scene modes are considered available only when reported by the camera HAL.
- Close-focus distance is a hardware hint, not proof of a dedicated macro lens.
- Portrait and Panorama remain unavailable until their actual capture pipelines are implemented.
- Unsupported modes must not be simulated with UI-only switches.

## Current verification

The self-timer, burst capture, and capability inspection source changes are committed to `main`.
GitHub Actions build and APK artifact verification are still required for these latest commits. Device-level image quality and camera-HAL behavior remain unverified.
