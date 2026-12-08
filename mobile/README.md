# Nexus GX Pro mobile
Android and iOS source for the RRR Tech Limited mobile browser beta. Android uses the system WebView. iOS uses WKWebView. Both support HTTPS navigation, search provider selection, social shortcuts and multiple tabs.
## Android 10 and later
With JDK 17 and Android SDK 35 installed, open Android in Android Studio. Use Generate Signed Bundle / APK with a publisher-owned release key to create a public APK. Keep that key for updates. For local debug testing run bash gradlew assembleDebug from Android. Build version is 0.1.0, application ID com.rrrtech.nexusgx.browser.
## iOS 16 and later
On a Mac with Xcode and XcodeGen installed, run xcodegen generate in iOS, open NexusGXPro.xcodeproj and select an iPhone simulator. For distribution set the signing team and a registered bundle ID, provide app icon and listing assets, archive and upload using App Store Connect.
## CI
The repository-root workflow builds an unsigned Android release and compiles the iPhone simulator target. Neither job publishes or signs a public release.
