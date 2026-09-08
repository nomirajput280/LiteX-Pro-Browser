package com.litex.pro

import com.litex.pro.browser.BrowserUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserUrlTest {
    @Test fun normalUrlIsPreserved() {
        assertEquals("https://example.com", BrowserUrl.resolve("https://example.com", "Google"))
    }

    @Test fun plainTextBecomesSearchUrl() {
        val result = BrowserUrl.resolve("hello world", "Google")
        assertTrue(result.startsWith("https://www.google.com/search?q="))
    }
}
