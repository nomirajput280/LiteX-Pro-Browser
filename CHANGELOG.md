# Changelog

## 5.0.0 — Public Launch Candidate hardening

- Final LiteX Pro monogram/icon integrated.
- Added real WireGuard userspace VPN integration.
- Added free WARP profile registration path and premium WireGuard import/paste path.
- Free VPN now proceeds directly to Android VPN consent and connection after profile setup.
- Encrypted AI API keys and VPN configuration with Android Keystore AES-GCM.
- Added one-time migration from v4 plaintext secret preferences.
- Added persistent bookmark folders and favorite handling.
- Added per-site camera/microphone permission prompts with explicit Allow/Block decisions.
- Revoked site permissions are no longer silently re-granted merely because Android app permission remains granted.
- Added secure-navigation statistics to Privacy Manager.
- Clear Records now clears history, bookmarks, AI chats and saved site permissions.
- Added share-to-LiteX text URL intent support.
- Added external URL handling for subsequent browser intents.
- Added configurable AI model IDs per provider.
- Hardened release signing/R8 configuration and added release keystore template.
- Added privacy policy, Play Store checklist and final build documentation.
- Updated branding/version/user-agent to LiteX Pro 5.0.
- Fixed download cancellation so queued downloads continue when a slot is freed.
- Fixed download foreground-service collector duplication on repeated starts.

## 5.1.0 — Native Android hardening

- Kept the project on native Kotlin/Jetpack architecture.
- Added WebView Safe Browsing.
- Restored HTTP navigation support required for a general-purpose browser.
- Added downloader range fallback for CDNs that reject ranged GET requests.
- Added basic JVM unit coverage for URL resolution and download progress.
- Bumped public launch candidate version to 5.1.0 / versionCode 31.

## Build-system hotfix
- Replaced Kotlin DSL settings/build scripts with Groovy Gradle scripts for broader AndroidIDE compatibility.
- Removed settings-level `dependencyResolutionManagement` / `RepositoriesMode` usage that was causing script compilation errors in the user's AndroidIDE environment.
- Project repositories are now declared in the root Gradle build.
