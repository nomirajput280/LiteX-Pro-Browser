package com.rrrtech.browser;

public class GxShieldTest {
    public static void main(String[] args) {
        for (String host : new String[]{"doubleclick.net", "Ad.DoubleClick.NET.", "a.b.google-analytics.com", "bat.bing.com"}) {
            if (!GxShield.blocks(host,false) || GxShield.blocks(host,true)) throw new AssertionError(host);
        }
        for (String host : new String[]{null, "", "notdoubleclick.net", "doubleclick.net.example.org", "nexoratech.xyz", "google.com"}) {
            if (GxShield.blocks(host,false)) throw new AssertionError(host);
        }
    }
}
