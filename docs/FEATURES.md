# Cam Max — Feature Specification

**Project:** Cam Max  
**Repository:** `suhansarkerzzz-afk/Cam-max`  
**Document status:** Planned specification — not implemented  
**Product scope:** Camera application only

## 1. Product goals

- Deliver the best practical photo and video quality supported by the device.
- Provide a premium professional camera experience with automatic Light and Dark themes.
- Include a dedicated AI Camera mode, prioritizing on-device/offline processing.
- Offer advanced manual controls while keeping Auto mode simple.
- Keep normal camera operation available without root access.
- Protect original captures and keep processing local by default.

## 2. Camera modes

- Auto Photo
- AI Camera
- Pro / Manual
- HDR Photo
- Night Photo
- Portrait
- Macro / Close-up (only when supported by the camera hardware)
- Panorama (subject to API and device support)
- Burst / Continuous Capture
- Self-timer
- Long Exposure (where supported)
- Focus Bracketing (where supported)
- Exposure Bracketing
- Motion Photo (only if a reliable implementation is supported)

## 3. Pro photo controls

- Manual ISO
- Shutter speed control
- Manual focus and focus distance
- White balance presets and Kelvin adjustment
- Exposure compensation
- AE / AF lock
- Manual lens selection when multiple camera IDs are exposed
- RAW (DNG) and RAW + JPEG capture when supported
- Focus peaking
- Histogram and RGB histogram
- Zebra exposure warnings
- Grid lines and horizon level
- Zoom controls and configurable zoom steps
- Capture format and quality settings

> Manual controls and RAW output depend on the device's Camera2 capabilities and camera HAL. Unsupported controls must be hidden or clearly disabled rather than falsely advertised.

## 4. Video camera

- Video recording with available resolutions and frame rates
- 720p and 1080p profiles when exposed by the device
- 30 FPS / 60 FPS where supported
- Video stabilization when supported
- Slow motion and time-lapse modes where supported
- Manual focus, exposure and white balance where supported
- Configurable video bitrate and quality profiles
- Microphone audio recording with permission
- External microphone support where Android exposes it
- Video snapshot
- Audio level meter
- Recording timer, storage estimate and thermal warning
- HDR video only when supported by the camera pipeline

## 5. AI Camera — offline-first

- On-device scene recognition
- Automatic scene-based exposure, focus and white balance suggestions
- AI-assisted HDR and night capture
- Face-aware exposure and portrait assistance
- Subject and object detection
- Subject tracking where performance permits
- Smart focus and exposure guidance
- Motion and blur detection
- AI noise reduction and detail enhancement
- Portrait subject segmentation and background blur
- AI color and white-balance assistance
- Optional online AI features only if separately enabled by the user

AI models must be selected and benchmarked for the target hardware. Models should load only when needed, support graceful fallback, and avoid blocking the camera preview. Offline operation is the priority; no cloud upload is required for core camera features.

## 6. Computational photography

- Multi-frame HDR processing
- Night-mode frame stacking
- Spatial and temporal noise reduction
- Detail recovery and controlled sharpening
- Color correction and tone mapping
- Lens distortion and vignetting correction when calibration data is available
- Chromatic aberration correction where practical
- Face-aware exposure
- Portrait segmentation and depth-based effects where data is available
- Deblur assistance where feasible

Processing must preserve the original capture and provide a fallback when a feature cannot run reliably.

## 7. Camera-based photo review and editing

This is a built-in part of the camera capture workflow, not a separate gallery product.

- Review the photo immediately after capture
- Crop, rotate and perspective correction
- Exposure, contrast, highlights and shadows
- White balance, temperature and tint
- Curves and HSL adjustments
- Sharpening and noise reduction
- Vignette and filters / LUTs
- Before-and-after comparison
- Non-destructive edits and restore-original option
- AI enhance, denoise and sharpen
- AI background removal and portrait retouching where feasible
- Optional AI object removal, upscaling and relighting after performance testing

## 8. Camera experience and usability

- Premium professional interface
- Automatic Light and Dark themes
- Quick access to photo, video and AI Camera
- Configurable capture controls
- Grid, level and framing guides
- Flash and torch controls where available
- Front-camera mirror preview option
- Optional timestamp / custom watermark
- Capture review and processing progress
- Storage-space and temperature warnings
- Accessible controls and clear permission explanations

## 9. Diagnostics and optional root integration

Root is optional. The camera must remain usable without root.

- Detect root availability without requesting it unnecessarily
- Detect Magisk, KernelSU or APatch only when present
- Camera2 capability report
- Camera ID and available stream configuration report
- Camera HAL / camera service diagnostic information where accessible
- Exportable camera logs with user consent
- Safe backup and restore of app-owned configuration
- Memory, GPU and thermal diagnostics
- Optional, reversible tuning only after explicit user confirmation

**Safety restrictions:** Never silently modify system files, camera HAL files, vendor partitions, kernel settings or root modules. Never flash anything or apply destructive system changes automatically. Clearly explain risks and require explicit confirmation for any optional root action.

## 10. Privacy and permissions

- Save captures locally by default
- No mandatory account or cloud service
- No automatic upload of photos or videos
- Camera permission only for camera use
- Microphone permission only for video audio
- Location permission optional for geotagging
- Explain storage and notification permissions when needed
- Provide clear controls for AI processing and optional network access

## 11. Technical direction

- Android application using Kotlin
- Camera2 API for advanced manual camera capabilities
- CameraX where it provides a more reliable workflow
- Jetpack Compose for the interface
- On-device AI using a suitable LiteRT / TensorFlow Lite or equivalent runtime
- NNAPI / GPU acceleration only when supported and stable
- Native code only where profiling demonstrates a real need
- Linux-based GitHub Actions for reproducible APK builds

Technology choices are provisional and must be validated against the target Android version and device.

## 12. Initial target device

- Device: Redmi Note 10 5G
- Device codename: `camellia`
- Model: `M2103K19PI`
- Hardware SKU reported: `camelliap`
- User-reported ROM: Infinity-X 4.3
- User-reported RAM: 6 GB
- Root: reported by user; root manager not yet confirmed

Before device-specific tuning, verify the installed Android version, ROM build fingerprint, Camera2 capabilities, camera IDs, available resolutions, RAW support, stabilization and root manager. Do not assume every listed feature is supported by this device.

## 13. Explicitly out of scope

Cam Max is a camera app, not a general utility suite. The following are excluded:

- Standalone gallery or full media manager
- QR / barcode scanner
- OCR or document scanner
- General file manager
- General-purpose AI assistant
- Unrelated system optimization or cleaner tools

## 14. Development status

All items in this document are planned, not implemented or tested.

Suggested implementation phases:

1. Verify device and Android camera capabilities.
2. Build the camera preview and reliable Auto Photo / Video capture.
3. Add Pro controls based on verified Camera2 support.
4. Add AI Camera and offline processing incrementally.
5. Add computational photography and camera-based editing.
6. Add diagnostics, optional root integration and performance testing.
7. Run device testing, fix defects and publish verified APK builds.

No feature should be marked complete until it has been implemented and tested on supported hardware.
