package com.alter.cbtjournal.data.llm

import android.util.Log
import de.kherud.llama.InferenceParameters
import de.kherud.llama.LlamaModel
import de.kherud.llama.ModelParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LlamaEngine @Inject constructor() {

    private val _progress = MutableStateFlow("")
    val progress: StateFlow<String> = _progress.asStateFlow()

    val isLoadedInMemory: Boolean get() = model != null

    private var model: LlamaModel? = null
    private val modelLock = Any()
    private val inferenceMutex = Mutex()

    fun getModelFile(): File? = LlmModelConfig.modelDir.listFiles()?.firstOrNull { it.extension == "gguf" }

    fun init() {
        val modelFile = getModelFile()
        val modelPath = modelFile?.absolutePath
            ?: throw IllegalStateException("Файл модели не найден в ${LlmModelConfig.modelDir.absolutePath}")
        Log.i(TAG, "Loading model: path=$modelPath, exists=${modelFile.exists()}, size=${modelFile.length()}, canRead=${modelFile.canRead()}")
        synchronized(modelLock) {
            if (model != null) return
            val params = ModelParameters()
                .setModel(modelPath)
                .setCtxSize(4096)
                .setGpuLayers(0)
                .setThreads(4)
            model = LlamaModel(params)
            Log.i(TAG, "Model loaded successfully")
        }
    }

    companion object {
        private const val TAG = "LlamaEngine"
    }

    suspend fun generate(systemPrompt: String, userPrompt: String): String = withContext(Dispatchers.IO) {
        inferenceMutex.withLock {
            val m = synchronized(modelLock) { model }
                ?: throw IllegalStateException("Модель не загружена")

            _progress.value = "Генерация..."

            val prompt = "<|im_start|>system\n$systemPrompt<|im_end|>\n" +
                "<|im_start|>user\n$userPrompt<|im_end|>\n" +
                "<|im_start|>assistant\n"

            val inferParams = InferenceParameters(prompt)
                .setTemperature(0.1f)
                .setNPredict(2048)
                .setStopStrings("<|im_end|>")

            val result = StringBuilder()
            try {
                for (output in m.generate(inferParams)) {
                    result.append(output.text)
                    _progress.value = "Генерация... ${result.length} символов"
                }
            } finally {
                _progress.value = ""
            }

            result.toString().trim()
        }
    }

    suspend fun release() {
        inferenceMutex.withLock {
            synchronized(modelLock) {
                try {
                    model?.close()
                } catch (_: Throwable) {
                }
                model = null
            }
        }
    }
}
