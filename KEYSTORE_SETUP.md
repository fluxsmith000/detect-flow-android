# Detect Flow — Keystore & Release Signing Setup

Your `applicationId` is fixed at **`com.example.detectflow`**. Every future update APK must keep this exact `applicationId` and be signed with the **same release keystore** so Android preserves users' local Room scripts, profiles, templates, settings, and history.

## 1. How to Create `release-keystore.jks`
```bash
keytool -genkeypair -v -keystore release-keystore.jks -alias detectflow -keyalg RSA -keysize 2048 -validity 10000
```
Never commit `*.jks` or `*.keystore` files to Git (blocked by `.gitignore`).

## 2. How to Keep It Safely Backed Up
- Back up `release-keystore.jks` in at least two encrypted locations (password manager + encrypted offline drive).
- Store `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` in your password manager.

## 3. How to Use It for Future APK Updates
Debug commands work without any keystore:
```bash
./gradlew clean
./gradlew test
./gradlew assembleDebug
```
Release builds require these four environment variables:
```bash
export ANDROID_KEYSTORE_PATH="/secure/path/release-keystore.jks"
export ANDROID_KEYSTORE_PASSWORD="your-keystore-password"
export ANDROID_KEY_ALIAS="detectflow"
export ANDROID_KEY_PASSWORD="your-key-password"
./gradlew assembleRelease
```

## 4. How to Configure the Same Key in GitHub Actions
1. Encode your keystore as single-line Base64 (`base64 -w 0 release-keystore.jks`).
2. Add these 4 repository secrets under **Settings -> Secrets and variables -> Actions**:
   - `ANDROID_KEYSTORE_BASE64`
   - `ANDROID_KEYSTORE_PASSWORD`
   - `ANDROID_KEY_ALIAS`
   - `ANDROID_KEY_PASSWORD`
