# LiteX Pro v5.1.0 — AndroidIDE / Android Studio release build

## Requirements
- JDK 17
- Android SDK Platform 35
- Android Build Tools compatible with the installed Android Gradle Plugin 8.6.1
- Internet access for Gradle dependency resolution

## Debug
1. Open the project root in Android Studio or AndroidIDE.
2. Let Gradle sync complete.
3. Run a clean build.
4. Install the debug APK on a real Android device.

## Release
1. Create a private release keystore.
2. Configure signing in `app/build.gradle.kts` or the IDE's signing configuration.
3. Run `assembleRelease` and inspect the generated APK.
4. Run `bundleRelease` for the Play Store AAB.
5. Verify the merged manifest contains the WireGuard `GoBackend$VpnService` with `specialUse` and its Play Console subtype property.
6. Verify R8 did not remove WebView, AI, download or WireGuard classes needed at runtime.

## VPN test matrix
- First connect -> Android VPN consent dialog.
- Free VPN -> create WARP profile -> connect -> verify external IP / WARP state.
- Premium -> import a known-good provider `.conf` -> connect/disconnect.
- Deny VPN consent -> app must remain disconnected and show an error.
- Network off/on while connected -> reconnect behavior must be checked on a physical device.
- Another VPN app active -> Android should enforce the normal one-VPN limitation.

## Downloads test matrix
- HTTP/HTTPS file with `Accept-Ranges: bytes`.
- File without Range support.
- Pause and resume.
- Process/app restart during download.
- Android 10+ public Downloads visibility.
- Notification permission denied.
- Large file and low-storage condition.

## Store readiness
Before public release, finish privacy policy, data-safety form, VPN/foreground-service declarations, content rating, screenshots, app icon, signed AAB and production device testing.
