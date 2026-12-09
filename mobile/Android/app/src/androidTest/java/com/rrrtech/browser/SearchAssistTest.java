package com.rrrtech.browser;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.Arrays;

public class SearchAssistTest {
    @Test public void onlyOwnedHttpsAssistEndpoint(){
        assertNotNull(SearchAssist.endpoint("https://search.aimarkaz.xyz/assist"));
        for(String x:Arrays.asList("http://aimarkaz.xyz/assist","https://aimarkaz.xyz.evil.test/assist",
            "https://aimarkaz.xyz@evil.test/assist","https://aimarkaz.xyz/other","https://aimarkaz.xyz/assist?k=1",
            "https://aimarkaz.xyz:8000/assist","https://aimarkaz.xyz/assist#fragment"))
            assertNull(SearchAssist.endpoint(x));
    }
    @Test public void suggestionsAreTermsNotLinks() throws Exception{
        assertEquals(Arrays.asList("Mehmed 92 TRT","tabii Urdu season four"),SearchAssist.parse(
            "{\"suggestions\":[\"fateh\",\"Mehmed 92 TRT\",\"https://example.com\",\"<b>bad</b>\",\"tabii Urdu season four\"]}","fateh"));
    }
}
