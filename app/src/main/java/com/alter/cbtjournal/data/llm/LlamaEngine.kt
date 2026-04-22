package com.alter.cbtjournal.data.llm

import android.app.Application
import android.util.Log
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class LlamaEngine @Inject constructor(
    private val application: Application
) {

    private val _progress = MutableStateFlow("")
    val progress: StateFlow<String> = _progress.asStateFlow()

    val isLoadedInMemory: Boolean get() = inference != null

    private var inference: LlmInference? = null
    private val engineLock = Any()
    private val inferenceMutex = Mutex()

    fun getModelFile(): File? {
        val f = File(LlmModelConfig.modelDir, LlmModelConfig.MODEL_FILENAME)
        return if (f.exists()) f else null
    }

    fun init() {
        val modelFile = getModelFile()
            ?: throw IllegalStateException("Файл модели не найден в ${LlmModelConfig.modelDir.absolutePath}")
        Log.i(TAG, "Loading model: path=${modelFile.absolutePath}, size=${modelFile.length() / 1_048_576}MB")

        synchronized(engineLock) {
            if (inference != null) return
            try {
                Log.i(TAG, "Trying GPU backend...")
                val options = LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(modelFile.absolutePath)
                    .setMaxTokens(4096)
                    .setPreferredBackend(LlmInference.Backend.GPU)
                    .build()
                inference = LlmInference.createFromOptions(application, options)
                Log.i(TAG, "Model loaded with GPU")
                return
            } catch (e: Throwable) {
                Log.w(TAG, "GPU failed: ${e.message}, falling back to CPU")
            }
            val cpuOptions = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(modelFile.absolutePath)
                .setMaxTokens(1024)
                .setPreferredBackend(LlmInference.Backend.CPU)
                .build()
            inference = LlmInference.createFromOptions(application, cpuOptions)
            Log.i(TAG, "Model loaded with CPU")
        }
    }

    suspend fun generate(systemPrompt: String, userPrompt: String): String = withContext(Dispatchers.IO) {
        inferenceMutex.withLock {
            val engine = synchronized(engineLock) { inference }
                ?: throw IllegalStateException("Модель не загружена")

            val t0 = System.currentTimeMillis()

            val prompt = "<|im_start|>system\n$systemPrompt<|im_end|>\n" +
                "<|im_start|>user\n$userPrompt<|im_end|>\n" +
                "<|im_start|>assistant\n"

            _progress.value = "Промпт: ${prompt.length} симв. Отправка..."
            Log.i(TAG, "generate: prompt ${prompt.length} chars")

            val sessionOptions = LlmInferenceSession.LlmInferenceSessionOptions.builder()
                .setTemperature(0.2f)
                .setTopK(40)
                .setTopP(0.95f)
                .build()

            val session = LlmInferenceSession.createFromOptions(engine, sessionOptions)
            val result = StringBuilder()
            var tokenCount = 0

            try {
                session.addQueryChunk(prompt)

                var lastTime = System.currentTimeMillis()
                var lastCount = 0
                var firstChunk = true
                var earlyStop = false

                suspendCancellableCoroutine<Unit> { cont ->
                    session.generateResponseAsync { partial, done ->
                        if (earlyStop) return@generateResponseAsync
                        if (firstChunk) {
                            val prefillSec = (System.currentTimeMillis() - t0) / 1000.0
                            _progress.value = "Промпт обработан за %.1fs. Генерация...".format(prefillSec)
                            Log.i(TAG, "generate: first chunk in %.1fs".format(prefillSec))
                            firstChunk = false
                        }
                        result.append(partial)
                        tokenCount++

                        val now = System.currentTimeMillis()
                        val dt = (now - lastTime) / 1000.0
                        if (dt >= 0.5) {
                            val recentTps = (tokenCount - lastCount) / dt
                            _progress.value = "Генерация: $tokenCount чанков • %.1f/с • ${result.length} симв.".format(recentTps)
                            lastTime = now
                            lastCount = tokenCount
                        }

                        if (!earlyStop && tokenCount % 10 == 0 && hasBalancedJson(result)) {
                            earlyStop = true
                            Log.i(TAG, "generate: balanced JSON found at $tokenCount chunks, stopping early")
                            _progress.value = "JSON готов (%d симв.), ожидание завершения...".format(result.length)
                            if (cont.isActive) cont.resume(Unit)
                            return@generateResponseAsync
                        }

                        if (done && cont.isActive) {
                            cont.resume(Unit)
                        }
                    }
                }
            } finally {
                val totalSec = (System.currentTimeMillis() - t0) / 1000.0
                Log.i(TAG, "generate: done in %.1fs, %d chunks, %d chars".format(totalSec, tokenCount, result.length))
                Log.i(TAG, "generate: result preview: ${result.toString().take(200)}")
                _progress.value = ""
                try { session.close() } catch (_: Throwable) {}
            }

            result.toString().trim()
        }
    }

    suspend fun release() {
        inferenceMutex.withLock {
            synchronized(engineLock) {
                try {
                    inference?.close()
                } catch (_: Throwable) {
                }
                inference = null
            }
        }
    }

    private fun hasBalancedJson(sb: StringBuilder): Boolean {
        var inString = false
        var escape = false
        var depth = 0
        var started = false
        for (i in 0 until sb.length) {
            val c = sb[i]
            if (escape) { escape = false; continue }
            if (c == '\\') { escape = true; continue }
            if (c == '"') { inString = !inString; continue }
            if (inString) continue
            when (c) {
                '{' -> { depth++; started = true }
                '}' -> {
                    depth--
                    if (started && depth == 0) return true
                }
            }
        }
        return false
    }

    companion object {
        private const val TAG = "LlamaEngine"
    }
}
