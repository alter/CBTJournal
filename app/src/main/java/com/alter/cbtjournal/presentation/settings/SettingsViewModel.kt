package com.alter.cbtjournal.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alter.cbtjournal.data.llm.LlmModelConfig
import com.alter.cbtjournal.data.llm.LlmModelStatus
import com.alter.cbtjournal.data.settings.DownloadPreferences
import com.alter.cbtjournal.domain.repository.LlmRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsState(
    val llmModelReady: Boolean = false,
    val modelsPath: String = "",
    val wifiOnlyDownload: Boolean = true
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val llmRepository: LlmRepository,
    private val downloadPreferences: DownloadPreferences
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState(
        modelsPath = LlmModelConfig.modelsBaseDir.absolutePath,
        wifiOnlyDownload = downloadPreferences.wifiOnlyDownload
    ))
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            llmRepository.modelStatus.collect { status ->
                _state.update { it.copy(llmModelReady = status is LlmModelStatus.Ready) }
            }
        }
    }

    fun setWifiOnlyDownload(enabled: Boolean) {
        downloadPreferences.wifiOnlyDownload = enabled
        _state.update { it.copy(wifiOnlyDownload = enabled) }
    }
}
