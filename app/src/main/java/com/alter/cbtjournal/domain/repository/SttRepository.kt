package com.alter.cbtjournal.domain.repository

import kotlinx.coroutines.flow.Flow

interface SttRepository {
    val isModelReady: Flow<Boolean>
    val partialResult: Flow<String>
    val finalResult: Flow<String>
    suspend fun initModel()
    suspend fun startListening()
    suspend fun stopListening()
    fun stopRecordingSync()
    fun release()
}
