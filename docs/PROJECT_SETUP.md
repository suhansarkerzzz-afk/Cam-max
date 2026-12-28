# Cam Max — Project Setup

## Approved project settings

- App name: Cam Max
- Package / application ID: `com.cammax.camera`
- Repository: `suhansarkerzzz-afk/Cam-max`
- Default branch: `main`
- Build environment: GitHub Actions on Ubuntu Linux
- Language: Kotlin
- UI: Jetpack Compose
- Minimum Android version: API 26 (Android 8.0)
- Compile / target SDK: 35
- Java: 17
- Android Gradle Plugin: 8.7.3
- Gradle: 8.9
- Initial version: 0.1.0 (versionCode 1)

## Initial project files

- `settings.gradle.kts`
- `build.gradle.kts`
- `gradle.properties`
- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/cammax/camera/MainActivity.kt`
- `.github/workflows/android.yml`
- `.gitignore`

## Current implementation boundary

This commit establishes the Android project and a placeholder Compose entry screen. It does not yet implement camera preview, photo capture, video recording, AI processing, manual controls, or root integration. CameraX dependencies are included for the next phase, but no camera session is started yet.

## Build

GitHub Actions runs:

```bash
gradle --no-daemon :app:assembleDebug
```

The debug APK is uploaded as the workflow artifact named `cam-max-debug`.

## Verification status

The project files have been committed. A successful build is not claimed until the GitHub Actions workflow completes successfully.
