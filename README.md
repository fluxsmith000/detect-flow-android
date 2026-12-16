# Detect Flow — Native Android Visual Automation App

**Tagline:** See the screen. Trigger the action.  
**Package:** `com.example.detectflow`  
**Min SDK:** 26 (Android 8.0) · **Target SDK:** 35 (Android 15)  
**Stack:** Kotlin · Jetpack Compose · Material 3 · Coroutines/StateFlow · Room · Kotlinx Serialization

## Privacy & Accessibility Disclosure
- **100% Local Processing:** Screen frames, cropped image templates, and scripts stay strictly on-device. No cloud server, no telemetry, no hidden analytics.
- **AccessibilityService Notice:** `DetectFlowAccessibilityService` is used strictly to dispatch user-authored touch gestures (tap, long press, double tap, swipe, drag, pinch) and optional API 28+ screen lock.
- **Zero Unrelated Permissions:** Never requests contacts, SMS, location, camera, or microphone permissions.

## Direct APK Updates (GitHub Releases)
- Update configuration lives separately in `UpdateConfig.kt` (owner, repository, release channel, `version.json` URL, APK download URL).
- Strict HTTPS enforcement, schema validation on `version.json`, SHA-256 verification before install, and `FileProvider` handover to Android's official Package Installer (never silent install).
- Local Room database, image templates, profiles, settings, and version history are preserved across updates as long as `applicationId` and signing keystore stay identical.

## Exact Release Process
1. Keep `applicationId = "com.example.detectflow"` and your release signing keystore (`release-keystore.jks`) unchanged and securely backed up.
2. Increment `versionCode` and `versionName` in `app/build.gradle.kts`.
3. Build a signed release APK: `./gradlew clean assembleRelease`.
4. Rename/copy the APK (e.g., `DetectFlow-v1.1.0.apk`) and generate its SHA-256 digest (`sha256sum DetectFlow-v1.1.0.apk`).
5. Update `version.json` with the matching `versionCode`, `versionName`, `apkUrl`, `fileSize`, and `sha256Checksum`.
6. Create a public GitHub Release tagged `v1.1.0`, upload both `DetectFlow-v1.1.0.apk` and `version.json` as release assets, and publish. See `RELEASE_GUIDE.md` for full step-by-step instructions.

## Build Commands
```bash
./gradlew clean
./gradlew test
./gradlew assembleDebug
```

## Known Android Platform Limitations & Migrations
1. **FLAG_SECURE / DRM screens:** Android returns black frames for banking/DRM screens under MediaProjection.
2. **System Gesture Recording:** Android blocks third-party apps from silently intercepting raw touch coordinates over protected windows; Detect Flow uses an explicit overlay capture pad in Quick Record Mode.
3. **Turn Screen Off:** Requires Android 9+ (API 28) `GLOBAL_ACTION_LOCK_SCREEN` and reports an unsupported state on API 26–27.
4. **Room Database v1 -> v2 Migration:** `MIGRATION_1_2` non-destructively preserves existing scripts and adds `profiles`, `script_versions`, Safe Mode, and Battery Mode columns.
