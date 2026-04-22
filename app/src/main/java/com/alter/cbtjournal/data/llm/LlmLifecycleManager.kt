package com.alter.cbtjournal.data.llm

import android.util.Log
import com.alter.cbtjournal.data.download.DownloadProgress
import com.alter.cbtjournal.data.download.ModelDownloadState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LlmLifecycleManager @Inject constructor(
    private val engine: LlamaEngine,
    private val downloadState: ModelDownloadState
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow<LlmModelStatus>(LlmModelStatus.NotDownloaded)
    val status: StateFlow<LlmModelStatus> = _status.asStateFlow()

    init {
        if (isModelFileValid()) {
            initEngine()
        }
        observeDownload()
    }

    private fun isModelFileValid(): Boolean {
        val dir = LlmModelConfig.modelDir
        val hasPartial = dir.listFiles()?.any { it.name.endsWith(".part") } == true
        if (hasPartial) return false
        val f = java.io.File(dir, LlmModelConfig.MODEL_FILENAME)
        return f.exists() && f.canRead() && f.length() > LlmModelConfig.MIN_VALID_FILE_SIZE
    }

    private fun initEngine() {
        _status.value = LlmModelStatus.Initializing
        scope.launch {
            try {
                val t0 = System.currentTimeMillis()
                engine.init()
                val loadSec = (System.currentTimeMillis() - t0) / 1000.0
                Log.i(TAG, "Model loaded in %.1fs".format(loadSec))
                _status.value = LlmModelStatus.Ready(loadTimeSec = loadSec)
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to init engine", e)
                val file = engine.getModelFile()
                val diag = buildString {
                    append(e.message ?: "Неизвестная ошибка")
                    append("\n\nДиагностика:")
                    append("\ndir=${LlmModelConfig.modelDir.absolutePath}")
                    append("\ndir.exists=${LlmModelConfig.modelDir.exists()}")
                    if (file != null) {
                        append("\nfile=${file.name}")
                        append("\nsize=${file.length() / 1_048_576}MB")
                        append("\ncanRead=${file.canRead()}")
                    } else {
                        append("\nfile=NOT FOUND")
                        val files = LlmModelConfig.modelDir.listFiles()
                        append("\ncontents=${files?.map { "${it.name}(${it.length()})" } ?: "null"}")
                    }
                }
                _status.value = LlmModelStatus.Error(diag)
            }
        }
    }

    companion object {
        private const val TAG = "LlmLifecycleManager"
    }

    private fun observeDownload() {
        scope.launch {
            downloadState.llmProgress.collect { progress ->
                when (progress) {
                    is DownloadProgress.Idle -> {}
                    is DownloadProgress.Downloading -> {
                        _status.value = LlmModelStatus.Downloading(
                            fraction = progress.fraction,
                            downloadedBytes = progress.downloadedBytes,
                            totalBytes = progress.totalBytes,
                            speedBytesPerSec = progress.speedBytesPerSec
                        )
                    }
                    is DownloadProgress.Done -> {
                        downloadState.resetLlm()
                        initEngine()
                    }
                    is DownloadProgress.Error -> {
                        _status.value = LlmModelStatus.Error(progress.message)
                        downloadState.resetLlm()
                    }
                }
            }
        }
    }

    fun release() {
        scope.launch {
            engine.release()
            _status.value = LlmModelStatus.NotDownloaded
        }
    }

    fun releaseBlocking() {
        kotlinx.coroutines.runBlocking {
            engine.release()
        }
        _status.value = LlmModelStatus.NotDownloaded
    }
}
