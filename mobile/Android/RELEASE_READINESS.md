# Nexus GX Pro Android release readiness

- GitHub debug builds use `com.rrrtech.nexusgx.browser.debug`; a Play release uses `com.rrrtech.nexusgx.browser`. Installing the latter does not transfer the debug app's sandbox. Export bookmarks before switching.
- Only the owner should create or use the release upload key. Keep it outside the repository, build artifacts and chat. For a new Play Console listing, enroll in Play App Signing and upload a signed AAB to internal testing. Reuse package and signing identity and increment versionCode for every update.
- Test two consecutive internal-track versions on a real supported Android phone. Check that the update appears, install it, and verify that saved bookmarks, history, text settings, and session preferences still work. Also test fresh launch, downloads on/off Wi-Fi and private mode.
- A same-key debug-to-debug QA run does not prove updates work across previous public debug builds or through Google Play. Do not publish unsigned AABs or call a candidate stable.
- Opt-in web search has no default provider. It needs an approved HTTPS SearXNG service configured before testing live queries. VPN opens Android settings only; Privacy Shield does not supply a VPN.
- Official Android guidance: https://developer.android.com/studio/publish/app-signing and https://developer.android.com/google/play/app-updates.
