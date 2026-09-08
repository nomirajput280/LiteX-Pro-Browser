# LiteX Pro v5.1 — Final Build Guide

## AndroidIDE / Android Studio

Requirements:
- Android SDK Platform 35
- Android Build Tools compatible with AGP 8.6.1
- JDK 17
- Gradle 8.7+ / IDE-managed Gradle

### Debug

```text
Android Studio/AndroidIDE → Sync Project with Gradle Files → Build > Make Project
```

Install the generated debug APK on a physical Android device and run the QA checklist in `docs/PLAY_STORE_RELEASE.md`.

### Release signing

Copy `keystore.properties.example` to `keystore.properties`, create the release JKS, and fill in the real values. The real file and keystore are ignored by git.

```text
Android Studio/AndroidIDE terminal → gradle clean bundleRelease assembleRelease
```

Expected outputs:
- `app/build/outputs/apk/release/app-release.apk`
- `app/build/outputs/bundle/release/app-release.aab`

## Current environment limitation

The source package was inspected and hardened here, but this environment does not contain an Android SDK, Gradle distribution, emulator or physical Android device. Therefore this package must not be described as device-tested until the above commands are run in AndroidIDE/Android Studio.

## Final pre-release gate

This source package is launch-candidate quality but must be compiled with Android SDK/Gradle on an Android build host before claiming a tested APK/AAB. Required gate: Gradle sync, unit tests, debug install, VPN consent/connect test, resumable download test, WebView permission test, release/R8 build, signing, and AAB validation.

## AndroidIDE build note
The project includes `gradlew` and `gradlew.bat`. The launcher delegates to the
Gradle distribution configured by AndroidIDE/Android Studio. AndroidIDE must
have a compatible Gradle 8.7 installation available.
