package com.alter.cbtjournal.domain.repository

import kotlinx.coroutines.flow.Flow

interface LlmRepository {
    val isModelReady: Flow<Boolean>
    val generationProgress: Flow<String>
    suspend fun initModel()
    suspend fun structureText(rawText: String): String
    fun release()
}
