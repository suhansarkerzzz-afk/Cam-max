# M5 — Photography Modes

## Implemented in source

- [x] Self timer: Off / 3s / 5s / 10s with countdown before capture.
- [x] Sequential burst capture: 1x / 3x / 5x. Stops the sequence after a failed shot.
- [x] Camera2 capability inspection for HDR/Night scene modes, maximum JPEG stream, 48MP-class output, and close-focus distance.
- [x] CameraX HDR extension integration when reported available.
- [x] CameraX Night extension integration when reported available.
- [x] CameraX Bokeh extension integration for Portrait when reported available.
- [x] Macro close-focus AF action when the lens reports a suitable minimum focus distance.
- [x] 48MP-class capture requests the maximum advertised JPEG stream and reads back the saved JPEG dimensions.

## Not yet complete

- [ ] Panorama capture and image-stitching pipeline. It is intentionally shown unavailable; a real stitching implementation is still needed.
- [ ] Device verification on Redmi Note 10 5G / camellia. Camera HAL and OEM extension support must be checked on the actual ROM.
- [ ] Verify real 48MP output dimensions and photo quality on the phone; the Camera2 advertised output size is only a capability signal.

## Capability rules

- HDR, Night, and Portrait are enabled only when CameraX Extensions reports availability for the selected lens.
- Macro mode uses close-focus AF; it does not claim a separate macro lens exists.
- 48MP mode is offered only when the selected lens advertises a JPEG stream of at least 40 million pixels. The saved image dimensions are displayed after capture.
- Panorama remains disabled until the capture and stitching pipeline is implemented and tested.
- Unsupported modes must never be simulated with UI-only switches.

## Build verification

- Build #22: successful for timer/burst and Camera2 capability detection.
- Build #24: successful for CameraX HDR/Night/Bokeh integration.
- Build #25: successful for maximum JPEG resolution selection.
- Build #26: successful for saved JPEG dimension inspection.
- Build #26 APK Artifact: `cam-max-debug`, artifact ID `18064146636`, size `17,956,117` bytes, SHA-256 (artifact ZIP) `ed9c7b5ad9532d1ba75698462cc5e168d54b03e9c9f98267f1d93415489c5328`.
- Extracted APK: `app-debug.apk`, size `18,841,895` bytes, SHA-256 `96e47e8bf71882ce41a916db66be05ec189baf5e20b431a78cd0c8f59da8ed3c`.

Cloud build and artifact checks do not replace device camera testing. M5 remains open until panorama is implemented and all supported modes are verified on the target phone.
