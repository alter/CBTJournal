package com.alter.cbtjournal.data.llm

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LlamaEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _progress = MutableStateFlow("")
    val progress: StateFlow<String> = _progress.asStateFlow()

    val modelDir: File get() = File(context.getExternalFilesDir(null), "llm-model")

    fun isModelDownloaded(): Boolean =
        modelDir.exists() && modelDir.listFiles()?.any { it.extension == "gguf" && !it.name.endsWith(".part") } == true

    fun getModelFile(): File? = modelDir.listFiles()?.firstOrNull { it.extension == "gguf" }

    fun init() {
        if (!isModelDownloaded()) return
        // TODO: Initialize llama.cpp with GGUF model file
        // val modelPath = getModelFile()?.absolutePath ?: return
        // val params = ModelParameters(modelPath).setNGpuLayers(0).setNContext(2048)
        // model = LlamaModel(params)
        _isReady.value = true
    }

    suspend fun generate(systemPrompt: String, userPrompt: String): String = withContext(Dispatchers.IO) {
        if (!_isReady.value) return@withContext "{}"

        _progress.value = "Генерация..."

        // TODO: Actual llama.cpp inference
        // val params = InferenceParameters("")
        //     .setTemperature(0.1f)
        //     .setStopStrings(listOf("}"))
        // val prompt = "<|im_start|>system\n$systemPrompt<|im_end|>\n<|im_start|>user\n$userPrompt<|im_end|>\n<|im_start|>assistant\n"
        // val result = StringBuilder()
        // for (token in model.generate(params.setPrompt(prompt))) {
        //     result.append(token)
        //     _progress.value = "Генерация... ${result.length} символов"
        // }

        _progress.value = ""
        // Return stub JSON for now until actual model is integrated
        "{}"
    }

    fun release() {
        _isReady.value = false
        // TODO: model?.close()
    }
}
