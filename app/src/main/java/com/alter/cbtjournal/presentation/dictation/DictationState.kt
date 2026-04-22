package com.alter.cbtjournal.presentation.dictation

data class DictationState(
    val isRecording: Boolean = false,
    val isProcessing: Boolean = false,
    val partialText: String = "",
    val finalText: String = "",
    val isModelReady: Boolean = false,
    val isLlmReady: Boolean = false,
    val isLlmInitializing: Boolean = false,
    val llmProgress: String = "",
    val savedEntryId: Long? = null,
    val parseError: String? = null,
    val parseDebugDump: String? = null
)
