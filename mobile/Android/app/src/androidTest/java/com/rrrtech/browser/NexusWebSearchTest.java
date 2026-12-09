package com.rrrtech.browser;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.net.URI;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class NexusWebSearchTest {
    @Test public void endpointRequiresHttpsAndExplicitSearchPath() {
        assertEquals(URI.create("https://example.org/searx/search"),
                NexusWebSearch.endpoint("https://example.org/searx/search"));
        for (String rejected : new String[]{"", "http://example.org/search", "https://example.org/",
                "https://user@example.org/search", "https://example.org/search?q=test",
                "https://example.org/search#frag", "https://example.org:99999/search"}) {
            assertNull(rejected, NexusWebSearch.endpoint(rejected));
        }
    }
    @Test public void resultsUsePlainTextAndRequireHttpsWithoutCredentials() throws Exception {
        List<NexusSearch.Result> results=NexusWebSearch.results(
            "{\"results\":[{\"url\":\"javascript:alert(1)\"},"
            +"{\"url\":\"http://example.org/a\"},"
            +"{\"url\":\"https://evil.example@example.org/a\"},"
            +"{\"url\":\"https://example.org/a\",\"title\":\"<b>Title</b>\",\"content\":\"<em>snippet</em>\"},"
            +"{\"url\":\"https://example.org/a\",\"title\":\"duplicate\"}]}");
        assertEquals(1,results.size());
        assertEquals("Title",results.get(0).title);
        assertEquals("example.org · snippet",results.get(0).detail);
    }
    @Test public void emptyResultsAreNotAProtocolError() throws Exception {
        assertTrue(NexusWebSearch.results("{\"results\":[]}").isEmpty());
    }
}
