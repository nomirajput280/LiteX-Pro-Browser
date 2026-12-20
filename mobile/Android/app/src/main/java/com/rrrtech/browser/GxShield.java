package com.rrrtech.browser;

import java.util.Locale;

final class GxShield {
    private static final String[] BLOCKED = {
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "google-analytics.com", "adservice.google.com", "ads.yahoo.com",
        "bat.bing.com", "connect.facebook.net", "analytics.tiktok.com",
        "pixel.adsafeprotected.com", "hotjar.com", "clarity.ms", "scorecardresearch.com"
    };

    static boolean blocks(String host, boolean mainFrame) {
        if (mainFrame || host == null || host.isEmpty()) return false;
        String name = host.toLowerCase(Locale.ROOT);
        if (name.endsWith(".")) name = name.substring(0, name.length()-1);
        for (String domain : BLOCKED) {
            if (name.equals(domain) || name.endsWith("." + domain)) return true;
        }
        return false;
    }
}
