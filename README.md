# Jack Storage (JS)

Android personal storage and daily-life companion.

- Package: `com.jackmiller.storageid`
- Kotlin + Jetpack Compose + Material 3
- Minimum target: Android 5.0 (API 21); compatibility is subject to dependency/build and device testing
- Adaptive rendering: app follows the device display/system refresh behavior; 120 FPS is not guaranteed
- File library via Android Storage Access Framework
- Audio mini-player, daily check-ins, travel distance and finance log
- Indonesian / English and light / dark theme
- GitHub Actions builds APK and AAB; push a tag such as `v1.0.0` to publish a GitHub Release.

## Build
```bash
gradle :app:assembleDebug :app:assembleRelease :app:bundleRelease
```

File metadata is saved locally; selected media stays in its original device or cloud-provider location.
