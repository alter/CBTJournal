package com.alter.cbtjournal.data.stt

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SherpaOnnxEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _partialResult = MutableStateFlow("")
    val partialResult: StateFlow<String> = _partialResult.asStateFlow()

    private val _finalResult = MutableStateFlow("")
    val finalResult: StateFlow<String> = _finalResult.asStateFlow()

    val modelDir: File get() = File(context.getExternalFilesDir(null), "stt-model")

    fun isModelDownloaded(): Boolean =
        modelDir.exists() && modelDir.listFiles()?.any { !it.name.endsWith(".part") } == true

    fun init() {
        if (!isModelDownloaded()) return
        // TODO: Initialize sherpa-onnx OnlineRecognizer with model files from modelDir
        // val config = OnlineModelConfig(...)
        // recognizer = OnlineRecognizer(config)
        _isReady.value = true
    }

    fun acceptWaveform(samples: ShortArray, sampleRate: Int) {
        if (!_isReady.value) return
        // TODO: Feed audio samples to recognizer
        // Convert ShortArray to FloatArray (normalize to [-1, 1])
        // recognizer.acceptWaveform(floatSamples, sampleRate)
        // val result = recognizer.getResult()
        // _partialResult.value = result.text
    }

    fun finalizeRecognition(): String {
        // TODO: Get final recognition result
        // recognizer.inputFinished()
        // val result = recognizer.getResult()
        val result = _partialResult.value
        _finalResult.value = result
        return result
    }

    fun reset() {
        _partialResult.value = ""
        _finalResult.value = ""
        // TODO: recognizer.reset()
    }

    fun release() {
        _isReady.value = false
        // TODO: recognizer.release()
    }
}
