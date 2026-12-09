# Nexus GX Pro for Android
Android 10+ prototype built on Android System WebView. Open the folder in Android Studio with JDK 17 and Android SDK 35. Build with ./gradlew assembleDebug (Windows: gradlew.bat assembleDebug). The APK is produced under app/build/outputs/apk/debug/.

The address bar opens HTTPS pages or searches with the selected provider. Use Tabs to switch or add a tab. The menu includes downloads, history, bookmarks, find, sharing and an image-blocking mode. Android Back navigates through the current tab. Private tabs use separate WebView profiles on compatible WebView installations. Explicitly saved bookmarks and downloaded files persist. Normal tab sessions are in memory by default. Users can opt in to local tab restore. History and bookmarks are stored on the device. Downloads support public HTTPS links; authenticated, blob and DRM streams are outside this prototype.

Before publishing, test on a device, particularly private cookie isolation, downloads, redirects, rotation and low-memory recovery. VPN, multi-device sync, compression proxies and advanced ad filtering are outside this build. The root workflow builds an unsigned APK and runs Android lint. Production distribution requires a release signing identity.

## Native start screen
Normal startup and new tabs show Nexus Home, not a search-engine website. The start screen works offline, with an address/search box, search-engine picker, four social shortcuts, bookmarks, history and the device Downloads screen. A private start screen omits normal-profile shortcuts. Bottom controls provide back, home, forward and a new tab. Choosing a search provider does not send any query until the user submits it. Existing HTTPS intent links still open their requested page.

To smoke-test a locally built debug APK on a device or emulator, install the APK with adb and run `python3 mobile/tests/android_home_smoke.py` from the repository root. The test exercises startup, home shortcuts and tab controls without visiting external sites.

## Restore tabs on startup
Enable **Browser menu → Restore tabs on startup**. The browser saves regular-tab addresses on this device only. It does not save private tabs or URL fragments in the session. At launch it reloads the selected regular tab and loads the others only when opened. Form state, scroll positions, full back stacks, and private sessions are not restored. To delete the saved session, choose **Turn off tab restore**.

To test the snapshot rules without the Android SDK:
```sh
mkdir -p /tmp/nexus-session-test
javac -d /tmp/nexus-session-test mobile/Android/app/src/main/java/com/rrrtech/browser/TabSession.java mobile/tests/TabSessionTest.java
java -cp /tmp/nexus-session-test com.rrrtech.browser.TabSessionTest
```
Real device checklist: opt in, open two normal tabs and a private tab, return to a normal tab, restart the app, and verify only the two normal tabs appear. Turn restore off and restart again to verify a single new Home tab.

## Android layout and tools preview
This iteration uses the provided screenshots as a layout reference, with Nexus branding: a light home theme, rounded search pill, normal/incognito tab switcher with list and grid modes, bottom toolbar, menu sheet and settings. Quick links and recents remain local; recents can be hidden. More Tools includes image blocking, per-app traffic since reboot, app-view screenshots, explicit clipboard paste, offline MHTML export, full screen, find, and a QR scanner on devices with Google Play services. QR results are previewed and do not open automatically. Notes stay on the device. AI Markaz and translation open external sites only on an explicit tap; Nexus sends no current page data to those services.

Screenshots and MHTML copies go to Downloads/Nexus. They are disabled in incognito tools. The Downloads shortcut opens Android's download manager for ordinary HTTPS file downloads. VPN settings opens Android's settings with an explanation; Nexus does not provide a tunnel or cloud compression proxy. This preview does not include an ad-filter list, account sync, in-app AI note generation or automatic web-page translation, nor protected media downloads.

Device checklist: light/night themes, engine selector, shortcuts, recents toggle, normal/incognito separation, tab grid/list, default-browser prompt, downloads, offline export, clipboard/manual paste, QR confirm-then-open, and system Back from full screen.

## Download Center, Desktop Site and Reader Mode
- Download Center tracks new regular Nexus downloads, including queued, active, waiting, failed and completed states. Open a completed file using Android's chooser, or cancel an incomplete transfer with confirmation. Android owns transfers and files; Downloads also has a system view. Incognito transfers are not indexed in Nexus; files explicitly saved there still exist on the device. There is no manual pause/resume or protected-media downloader.
- Desktop Site changes the current tab's user agent using the installed WebView major version and reloads that page; switch back through More Tools. A site can still choose its own layout. It does not replace the WebView engine.
- Reader Mode displays article/main text from the open page in a local text-only panel with adjustable type; it does not transmit or retain content. Unsupported or short pages show an unavailable message.
