# Detect Flow Privacy Policy

Detect Flow operates exclusively on your local Android device.

1. **No Data Collection:** Detect Flow collects zero personal data, usage analytics, crash telemetry, or screen imagery.
2. **Local Storage Only:** Script metadata and execution history are stored in a private local Room database. Image templates are saved in `Context.filesDir/templates` and are never shared unless you explicitly export a `.detectflow` file.
3. **User-Controlled Permissions:** AccessibilityService, Display Over Other Apps, MediaProjection, and Notifications require explicit Android system approval and can be revoked at any time.
