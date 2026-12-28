# Cam Max

A camera-only Android application focused on photo and video quality.

## Project configuration

- **Application ID:** `com.cammax.camera`
- **Platform:** Android
- **Language:** Kotlin
- **UI:** Jetpack Compose
- **Camera stack:** Camera2 / CameraX
- **Build:** GitHub Actions on Ubuntu Linux
- **Minimum Android:** API 26
- **Initial version:** 0.1.0

## Current status

The initial Android project structure and a placeholder Compose launch screen are in place. Camera preview and capture are not implemented yet.

All feature commitments are tracked in [Feature Specification](docs/FEATURES.md). Device-specific capability verification is tracked in [Device Audit](docs/DEVICE_AUDIT.md). Build configuration is documented in [Project Setup](docs/PROJECT_SETUP.md).

## Build

GitHub Actions builds the debug APK with:

```bash
gradle --no-daemon :app:assembleDebug
```

The APK is published as the `cam-max-debug` workflow artifact after a successful run.

## Scope

Cam Max is a camera app only. It does not aim to be a standalone gallery, QR scanner, document scanner, file manager, or general-purpose assistant.
