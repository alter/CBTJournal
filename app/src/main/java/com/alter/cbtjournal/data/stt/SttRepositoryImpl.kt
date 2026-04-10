package com.alter.cbtjournal.data.stt

import com.alter.cbtjournal.domain.repository.SttRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SttRepositoryImpl @Inject constructor(
    private val engine: SherpaOnnxEngine,
    private val audioRecorder: AudioRecorder
) : SttRepository {

    private var recordingJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val isModelReady: Flow<Boolean> = engine.isReady

    override val partialResult: Flow<String> = engine.partialResult

    override val finalResult: Flow<String> = engine.finalResult

    override suspend fun initModel() = engine.init()

    override suspend fun startListening() {
        audioRecorder.stopRecording()
        recordingJob?.cancel()
        engine.reset()
        recordingJob = scope.launch {
            launch {
                audioRecorder.audioData.collect { samples ->
                    engine.acceptWaveform(samples, AudioRecorder.SAMPLE_RATE)
                }
            }
            audioRecorder.startRecording()
        }
    }

    override suspend fun stopListening() {
        audioRecorder.stopRecording()
        recordingJob?.cancelAndJoin()
        recordingJob = null
        engine.finalizeRecognition()
    }

    override fun stopRecordingSync() {
        audioRecorder.stopRecording()
        recordingJob?.cancel()
        recordingJob = null
    }

    override fun release() {
        audioRecorder.stopRecording()
        scope.cancel()
        engine.release()
    }
}
