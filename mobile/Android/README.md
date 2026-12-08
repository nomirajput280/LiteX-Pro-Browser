# Nexus GX Pro for Android
Android 10+ prototype built on Android System WebView. Open the folder in Android Studio with JDK 17 and Android SDK 35. Build with ./gradlew assembleDebug (Windows: gradlew.bat assembleDebug). The APK is produced under app/build/outputs/apk/debug/.

The address bar opens HTTPS pages or searches with the selected provider. Use Tabs to switch or add a tab. The menu includes downloads, history, bookmarks, find, sharing and an image-blocking mode. Android Back navigates through the current tab. Private tabs use separate WebView profiles on compatible WebView installations. Explicitly saved bookmarks and downloaded files persist. Normal tab sessions are in memory. Only normal history and bookmarks are saved across launches. Downloads support public HTTPS links; authenticated, blob and DRM streams are outside this prototype.

Before publishing, test on a device, particularly private cookie isolation, downloads, redirects, rotation and low-memory recovery. VPN, multi-device sync, compression proxies and advanced ad filtering are outside this build. The root workflow builds an unsigned APK and runs Android lint. Production distribution requires a release signing identity.

## Native start screen
Normal startup and new tabs show Nexus Home, not a search-engine website. The start screen works offline, with an address/search box, search-engine picker, four social shortcuts, bookmarks, history and the device Downloads screen. A private start screen omits normal-profile shortcuts. Bottom controls provide back, home, forward and a new tab. Choosing a search provider does not send any query until the user submits it. Existing HTTPS intent links still open their requested page.

To smoke-test a locally built debug APK on a device or emulator, install the APK with adb and run `python3 mobile/tests/android_home_smoke.py` from the repository root. The test exercises startup, home shortcuts and tab controls without visiting external sites.
