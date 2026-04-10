package com.alter.cbtjournal.presentation.settings

import androidx.lifecycle.ViewModel
import com.alter.cbtjournal.data.llm.LlamaEngine
import com.alter.cbtjournal.data.stt.SherpaOnnxEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class SettingsState(
    val sttModelReady: Boolean = false,
    val llmModelReady: Boolean = false,
    val modelsPath: String = ""
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val sttEngine: SherpaOnnxEngine,
    private val llmEngine: LlamaEngine
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    init {
        refreshModelStatus()
    }

    fun refreshModelStatus() {
        _state.update {
            SettingsState(
                sttModelReady = sttEngine.isModelDownloaded(),
                llmModelReady = llmEngine.isModelDownloaded(),
                modelsPath = sttEngine.modelDir.parentFile?.absolutePath ?: ""
            )
        }
    }
}
