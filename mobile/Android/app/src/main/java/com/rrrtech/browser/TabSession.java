package com.rrrtech.browser;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class TabSession {
    static final int MAX_TABS = 16;
    private static final int MAX_URL_LENGTH = 4096;

    static final class Entry {
        final boolean privateTab;
        final String url;
        Entry(boolean privateTab, String url) {
            this.privateTab = privateTab;
            this.url = url;
        }
    }

    final List<String> urls; // Empty string denotes Nexus Home.
    final int selected;

    private TabSession(List<String> urls, int selected) {
        this.urls = Collections.unmodifiableList(urls);
        this.selected = selected;
    }

    static TabSession snapshot(List<Entry> entries, int active, int lastNormal) {
        List<String> urls = new ArrayList<>();
        int selected = -1, fallback = -1;
        for (int i = 0; i < entries.size() && urls.size() < MAX_TABS; i++) {
            Entry entry = entries.get(i);
            if (entry.privateTab) continue;
            if (i == active) selected = urls.size();
            if (i == lastNormal) fallback = urls.size();
            urls.add(restorableUrl(entry.url));
        }
        return new TabSession(urls, selected >= 0 ? selected
                : fallback >= 0 ? fallback : Math.max(0, urls.size() - 1));
    }

    static String restorableUrl(String value) {
        if (value == null || value.isEmpty() || value.length() > MAX_URL_LENGTH) return "";
        try {
            URI uri = URI.create(value);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getRawUserInfo() != null) return "";
            // Fragment data (including some sign-in responses) isn't needed for session restore.
            int fragment = value.indexOf('#');
            return fragment < 0 ? value : value.substring(0, fragment);
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }

    static int boundedSelection(int index, int count) {
        return index >= 0 && index < count ? index : 0;
    }
}
