# LiteX Pro build environment

The previous AndroidIDE failure used Gradle 6.1.1 against AGP 8.6.1. That combination is unsupported. AGP 8.6 requires Gradle 8.7. This package therefore bootstraps Gradle 8.7 from the wrapper script before invoking the build.

Expected first-run behavior:
1. `gradlew assembleDebug` prints `LiteX Pro: provisioning Gradle 8.7...`
2. Gradle 8.7 downloads if not cached.
3. The Android Gradle Plugin 8.6.1 is resolved.
