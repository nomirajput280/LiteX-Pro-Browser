package com.litex.pro

import com.litex.pro.data.DownloadItem
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadItemTest {
    @Test fun progressIsClamped() {
        val item = DownloadItem("1", "https://example.com/a", "a", totalBytes = 100, downloadedBytes = 50)
        assertEquals(0.5f, item.progress, 0.0001f)
        assertEquals(50, item.progressPercent)
    }
}
