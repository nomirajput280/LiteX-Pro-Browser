package com.rrrtech.browser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class TabSessionTest {
    private static void expect(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        List<TabSession.Entry> mixed = Arrays.asList(
            new TabSession.Entry(false, null),
            new TabSession.Entry(true, "https://private.example/secret?q=detail"),
            new TabSession.Entry(false, "https://example.com/find?q=hello#transient"));
        TabSession regular = TabSession.snapshot(mixed, 2, 0);
        expect(regular.urls.equals(Arrays.asList("", "https://example.com/find?q=hello")),
                "Keep normal tabs ordered and exclude private URLs");
        expect(regular.selected == 1, "Remap selection past a private tab");
        expect(TabSession.snapshot(mixed, 1, 0).selected == 0,
                "Return to the last normal tab when private tab was active");
        expect(TabSession.snapshot(mixed.subList(1, 2), 0, -1).urls.isEmpty(),
                "Do not save a private-only session");
        expect(TabSession.restorableUrl("http://example.com").isEmpty(), "Reject plaintext");
        expect(TabSession.restorableUrl("https://person:password@example.com").isEmpty(), "Reject credentials");
        expect(TabSession.restorableUrl("https://").isEmpty(), "Reject malformed URL");
        expect(TabSession.boundedSelection(9, 2) == 0, "Ignore invalid selection");
        List<TabSession.Entry> excess = new ArrayList<>();
        for (int n = 0; n < 18; n++) excess.add(new TabSession.Entry(false, null));
        expect(TabSession.snapshot(excess, 0, 0).urls.size() == 16, "Limit restore size");
        System.out.println("9 tab-session checks passed");
    }
}
