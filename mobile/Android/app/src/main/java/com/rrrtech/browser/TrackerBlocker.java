package com.rrrtech.browser;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Small, intentionally incomplete list of known measurement hosts. No network or logging. */
final class TrackerBlocker {
    private static final String[] TRACKER_HOSTS = {
        "google-analytics.com", "stats.g.doubleclick.net", "scorecardresearch.com",
        "quantserve.com", "analytics.twitter.com", "bat.bing.com"
    };

    static final class Tab {
        // Per-tab state only, including in Incognito. WebView invokes interception off the UI thread.
        volatile String topHost = "";
        private final java.util.concurrent.atomic.AtomicInteger blocked = new java.util.concurrent.atomic.AtomicInteger();
        void countBlocked(){blocked.updateAndGet(n->n==Integer.MAX_VALUE?n:n+1);}
        int blockedCount(){return blocked.get();}
        private final Set<String> pausedSites = ConcurrentHashMap.newKeySet();
        boolean paused(String host) { return pausedSites.contains(host); }
        void pause(String host) { if (!host.isEmpty() && pausedSites.size() < 64) pausedSites.add(host); }
        void resume(String host) { pausedSites.remove(host); }
    }

    static String host(String value) {
        if (value == null) return "";
        String h = value.toLowerCase(Locale.ROOT);
        if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        return h;
    }

    private static boolean suffix(String host, String base) {
        return host.equals(base) || host.endsWith("." + base);
    }

    static boolean blocks(boolean enabled, Tab tab, String scheme, String requestHost, String method) {
        if (!enabled || !"https".equalsIgnoreCase(scheme)
                || !("GET".equals(method) || "HEAD".equals(method))) return false;
        String top = tab.topHost;
        String target = host(requestHost);
        if (top.isEmpty() || target.isEmpty() || tab.paused(top)
                || suffix(target, top) || suffix(top, target)) return false;
        for (String tracker : TRACKER_HOSTS) {
            if (suffix(target, tracker) && !suffix(top, tracker)) return true;
        }
        return false;
    }

    private TrackerBlocker() {}
}
