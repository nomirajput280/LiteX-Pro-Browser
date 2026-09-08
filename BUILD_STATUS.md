# LiteX Pro v8.0 Build Status

## What was fixed
- Java 17 Android compile options added to the app module where absent.
- Pro domain foundation retained and packaged.
- Desktop CMake host retained.
- Chromium remains an external, pinned dependency rather than being falsely represented as embedded.

## BrowserTab source files found
/mnt/data/LiteXPro-v8-build/LiteXPro-fixed/app/src/main/java/com/litex/pro/browser/BrowserTab.kt

## Build
Use a machine with Android SDK + Gradle network/cache available:

```bash
./gradlew clean assembleDebug
```

If the project wrapper is configured to provision Gradle automatically, Gradle must be able to reach its distribution service. Alternatively install/use the wrapper's configured Gradle distribution in a connected environment.

## Desktop
The CMake host is buildable independently:

```bash
cmake -S desktop -B desktop/build
cmake --build desktop/build
```

The host is a product integration boundary. Full Chromium embedding still requires a Chromium checkout and platform-specific build prerequisites.
