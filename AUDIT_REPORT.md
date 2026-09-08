# LiteX Pro v5.0 Source Audit

## Inspected

- Latest supplied `LiteXPro-v5.0-launch-candidate.zip` source tree.
- UC Browser reference screenshots supplied in the conversation.
- Final LiteX Pro monogram/icon asset included in the source package.

## Major gaps found and hardened

1. **Secrets were stored in plaintext SharedPreferences.**
   - Added Android Keystore AES-GCM SecureStore.
   - Added one-time migration for old API keys and VPN config.

2. **Per-site permission revoke was not a complete privacy flow.**
   - Added explicit Allow/Block site prompt.
   - Revoke now prevents automatic re-grant based only on Android runtime permission.

3. **Bookmark folder creation was only UI state.**
   - Added persistent bookmark folder storage and folder creation.

4. **Free VPN button only created a profile.**
   - Free WARP setup now proceeds to Android VPN consent and connection when registration succeeds.

5. **Queued downloads could stop progressing after cancellation.**
   - Queue scheduling now runs after cancellation.

6. **Download foreground service could accumulate duplicate collectors.**
   - Repeated starts now cancel the previous collector before creating a new one.

7. **External shared URLs were not fully handled after Activity creation.**
   - Added `ACTION_SEND` support and `onNewIntent` URL/text handling.

8. **AI model IDs were fixed.**
   - Added user-editable model IDs per configured provider.

9. **Release signing was not prepared.**
   - Added conditional release signing configuration and `keystore.properties.example`.
   - Enabled R8 + resource shrinking.

10. **Launch documentation was incomplete.**
    - Added privacy policy template, Play Store checklist, final build guide and audit report.

## Deliberately not faked

- No fake VPN server or fake Protected state.
- No fake paid subscription backend.
- No claim of device-tested APK.
- No DRM/access-control bypass downloader.
- No fabricated account/cloud sync service.

## Remaining physical QA

The source package still requires a real Android build environment and physical-device/emulator testing for:

- Gradle dependency resolution.
- Android SDK 35 build.
- WebView behavior on target devices.
- WireGuard/WARP connection and reconnect behavior.
- Range/non-Range download servers and process death.
- R8 release output.
- Signed APK/AAB installation and Play Console validation.
