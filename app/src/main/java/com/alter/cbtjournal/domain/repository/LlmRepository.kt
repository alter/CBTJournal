package com.alter.cbtjournal.domain.repository

import com.alter.cbtjournal.data.llm.LlmModelStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface LlmRepository {
    val modelStatus: StateFlow<LlmModelStatus>
    val generationProgress: Flow<String>
    fun requestDownload()
    fun requestDelete()
    suspend fun structureText(rawText: String): String
}
