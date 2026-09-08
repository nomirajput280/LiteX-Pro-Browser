# LiteX Pro release rules
# WireGuard is an embedded VPN backend with reflection/service discovery in the Android layer.
-keep class com.wireguard.** { *; }
-dontwarn com.wireguard.**

# Keep our foreground services and manifest entry points.
-keep class com.litex.pro.download.DownloadService { *; }
-keep class com.litex.pro.MainActivity { *; }
