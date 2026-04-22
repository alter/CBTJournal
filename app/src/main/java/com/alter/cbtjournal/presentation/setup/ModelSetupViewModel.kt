package com.alter.cbtjournal.presentation.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alter.cbtjournal.data.llm.LlmModelConfig
import com.alter.cbtjournal.data.llm.LlmModelStatus
import com.alter.cbtjournal.domain.repository.LlmRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class ModelSetupState(
    val llmModelReady: Boolean = false,
    val llmLoadInfo: String = "",
    val llmDownloadProgress: Float = 0f,
    val llmDownloadedBytes: Long = 0L,
    val llmTotalBytes: Long = 0L,
    val llmSpeedBytesPerSec: Long = 0L,
    val llmPartialExists: Boolean = false,
    val llmIsDownloading: Boolean = false,
    val llmIsInitializing: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ModelSetupViewModel @Inject constructor(
    private val llmRepository: LlmRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ModelSetupState())
    val state: StateFlow<ModelSetupState> = _state.asStateFlow()

    init {
        observeModelStatus()
    }

    private fun observeModelStatus() {
        viewModelScope.launch {
            llmRepository.modelStatus.collect { status ->
                _state.update { current ->
                    when (status) {
                        is LlmModelStatus.NotDownloaded -> current.copy(
                            llmModelReady = false,
                            llmIsDownloading = false,
                            llmIsInitializing = false,
                            llmDownloadProgress = 0f,
                            llmPartialExists = hasPartialFile(LlmModelConfig.modelDir),
                            error = null
                        )
                        is LlmModelStatus.Downloading -> current.copy(
                            llmModelReady = false,
                            llmIsDownloading = true,
                            llmIsInitializing = false,
                            llmDownloadProgress = status.fraction,
                            llmDownloadedBytes = status.downloadedBytes,
                            llmTotalBytes = status.totalBytes,
                            llmSpeedBytesPerSec = status.speedBytesPerSec,
                            error = null
                        )
                        is LlmModelStatus.Initializing -> current.copy(
                            llmModelReady = false,
                            llmIsDownloading = false,
                            llmIsInitializing = true,
                            llmDownloadProgress = 1f,
                            llmPartialExists = false,
                            error = null
                        )
                        is LlmModelStatus.Ready -> current.copy(
                            llmModelReady = true,
                            llmLoadInfo = "Загружена за %.0fs".format(status.loadTimeSec),
                            llmIsDownloading = false,
                            llmIsInitializing = false,
                            llmDownloadProgress = 1f,
                            llmPartialExists = false,
                            error = null
                        )
                        is LlmModelStatus.Error -> current.copy(
                            llmModelReady = false,
                            llmIsDownloading = false,
                            llmIsInitializing = false,
                            llmPartialExists = hasPartialFile(LlmModelConfig.modelDir),
                            error = status.message
                        )
                    }
                }
            }
        }
    }

    private fun hasPartialFile(dir: File): Boolean =
        dir.exists() && dir.listFiles()?.any { it.name.endsWith(".part") } == true

    fun downloadLlmModel() {
        try {
            llmRepository.requestDownload()
        } catch (e: IllegalStateException) {
            _state.update { it.copy(error = e.message) }
        }
    }

    fun deleteLlmModel() {
        viewModelScope.launch(Dispatchers.IO) {
            llmRepository.requestDelete()
        }
    }
}
