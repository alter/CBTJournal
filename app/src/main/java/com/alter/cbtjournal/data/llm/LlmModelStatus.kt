package com.alter.cbtjournal.data.llm

sealed class LlmModelStatus {
    data object NotDownloaded : LlmModelStatus()
    data class Downloading(
        val fraction: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long
    ) : LlmModelStatus()
    data object Initializing : LlmModelStatus()
    data class Ready(val loadTimeSec: Double = 0.0) : LlmModelStatus()
    data class Error(val message: String) : LlmModelStatus()
}
