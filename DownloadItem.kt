package com.litex.pro.data

data class DownloadItem(
    val id: String,
    val url: String,
    val fileName: String,
    val mimeType: String = "application/octet-stream",
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: DownloadStatus = DownloadStatus.PENDING,
    val threads: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long = 0L,
    val tempPath: String = "",
    val mediaUri: String = "",
    val error: String = ""
) {
    val progress: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    val progressPercent: Int get() = (progress * 100).toInt()
}

enum class DownloadStatus { PENDING, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED }
