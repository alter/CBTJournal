package com.alter.cbtjournal.data.stt

import com.alter.cbtjournal.domain.repository.SttRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SttRepositoryImpl @Inject constructor(
    private val engine: AndroidSpeechEngine
) : SttRepository {

    override val isModelReady: Flow<Boolean> = engine.isReady

    override val partialResult: Flow<String> = engine.partialResult

    override val finalResult: Flow<String> = engine.finalResult

    override suspend fun initModel() {}

    override suspend fun startListening() {
        withContext(Dispatchers.Main) {
            engine.startListening()
        }
    }

    override suspend fun stopListening() {
        withContext(Dispatchers.Main) {
            engine.stopListening()
        }
    }

    override fun stopRecordingSync() {
        engine.cancel()
    }

    override fun release() {
        engine.release()
    }
}
