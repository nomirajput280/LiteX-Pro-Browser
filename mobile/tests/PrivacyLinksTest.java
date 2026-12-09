package com.rrrtech.browser;
public final class PrivacyLinksTest {
    private static void eq(String original,String expected){
        if(!expected.equals(PrivacyLinks.clean(original)))throw new AssertionError(original);
    }
    public static void main(String[] args){
        eq("https://example.org/a?utm_source=z&id=42#read","https://example.org/a?id=42#read");
        eq("https://example.org/a?fbclid=abc&gclid=z","https://example.org/a");
        eq("https://example.org/a?%75tm_medium=abc&q=a%26b","https://example.org/a?q=a%26b");
        eq("https://example.org/a?sig=secret&utm_source=z","https://example.org/a?sig=secret&utm_source=z");
        eq("https://example.org/a?X-Amz-Date=T&gclid=z","https://example.org/a?X-Amz-Date=T&gclid=z");
        eq("https://example.org/a?q=x","https://example.org/a?q=x");
        eq("http://example.org/a?utm_source=z","http://example.org/a?utm_source=z");
        eq("https://example.org/a?utm_source=z#frag","https://example.org/a#frag");
        eq("https://example.org/a?UTM_SOURCE=z","https://example.org/a");
        TrackerBlocker.Tab tab=new TrackerBlocker.Tab();tab.countBlocked();tab.countBlocked();
        if(tab.blockedCount()!=2||new TrackerBlocker.Tab().blockedCount()!=0)throw new AssertionError("Counter not isolated to the tab");
        System.out.println("Clean-link cases and per-tab count isolation passed.");
    }
}
