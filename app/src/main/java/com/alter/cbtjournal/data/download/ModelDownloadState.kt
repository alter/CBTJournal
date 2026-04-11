package com.alter.cbtjournal.data.download

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed class DownloadProgress {
    data object Idle : DownloadProgress()
    data class Downloading(
        val fraction: Float,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L,
        val speedBytesPerSec: Long = 0L
    ) : DownloadProgress()
    data object Done : DownloadProgress()
    data class Error(val message: String) : DownloadProgress()
}

@Singleton
class ModelDownloadState @Inject constructor() {
    private val _llmProgress = MutableStateFlow<DownloadProgress>(DownloadProgress.Idle)
    val llmProgress: StateFlow<DownloadProgress> = _llmProgress.asStateFlow()

    fun updateLlm(progress: DownloadProgress) {
        _llmProgress.value = progress
    }

    fun resetLlm() {
        _llmProgress.value = DownloadProgress.Idle
    }
}
