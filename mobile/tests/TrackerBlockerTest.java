package com.rrrtech.browser;
public final class TrackerBlockerTest {
    private static void expect(String test, boolean expected, boolean actual) {
        if (expected != actual) throw new AssertionError(test + ": " + actual);
    }
    public static void main(String[] args) {
        TrackerBlocker.Tab tab = new TrackerBlocker.Tab();
        expect("unknown top frame", false, TrackerBlocker.blocks(true, tab, "https", "google-analytics.com", "GET"));
        tab.topHost = "example.org";
        expect("off by default", false, TrackerBlocker.blocks(false, tab, "https", "google-analytics.com", "GET"));
        expect("known tracker", true, TrackerBlocker.blocks(true, tab, "https", "Google-Analytics.Com.", "GET"));
        expect("known tracker subdomain", true, TrackerBlocker.blocks(true, tab, "https", "www.google-analytics.com", "HEAD"));
        expect("host lookalike", false, TrackerBlocker.blocks(true, tab, "https", "notgoogle-analytics.com", "GET"));
        expect("suffix lookalike", false, TrackerBlocker.blocks(true, tab, "https", "google-analytics.com.example.net", "GET"));
        expect("unlisted resource", false, TrackerBlocker.blocks(true, tab, "https", "cdn.example.net", "GET"));
        expect("non-GET/HEAD", false, TrackerBlocker.blocks(true, tab, "https", "google-analytics.com", "POST"));
        expect("other protocol", false, TrackerBlocker.blocks(true, tab, "blob", "google-analytics.com", "GET"));
        tab.pause("example.org");
        expect("site paused", false, TrackerBlocker.blocks(true, tab, "https", "google-analytics.com", "GET"));
        tab.topHost = "different.example.org";
        expect("other site continues blocking", true, TrackerBlocker.blocks(true, tab, "https", "google-analytics.com", "GET"));
        tab.topHost = "example.org";
        TrackerBlocker.Tab another = new TrackerBlocker.Tab();
        another.topHost = tab.topHost;
        expect("exception is not shared with another tab", true, TrackerBlocker.blocks(true, another, "https", "google-analytics.com", "GET"));
        tab.resume("example.org");
        expect("site resumed", true, TrackerBlocker.blocks(true, tab, "https", "google-analytics.com", "GET"));
        tab.topHost = "docs.google-analytics.com";
        expect("same tracker family first party", false, TrackerBlocker.blocks(true, tab, "https", "www.google-analytics.com", "GET"));
        System.out.println("TrackerBlocker: all 14 rules passed.");
    }
}
