package com.alter.cbtjournal.presentation.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alter.cbtjournal.data.llm.LlamaEngine
import com.alter.cbtjournal.data.stt.SherpaOnnxEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

data class ModelSetupState(
    val sttModelReady: Boolean = false,
    val llmModelReady: Boolean = false,
    val sttDownloadProgress: Float = 0f,
    val llmDownloadProgress: Float = 0f,
    val sttPartialExists: Boolean = false,
    val llmPartialExists: Boolean = false,
    val isDownloading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ModelSetupViewModel @Inject constructor(
    private val sttEngine: SherpaOnnxEngine,
    private val llmEngine: LlamaEngine
) : ViewModel() {

    private val _state = MutableStateFlow(ModelSetupState())
    val state: StateFlow<ModelSetupState> = _state.asStateFlow()

    init {
        checkModels()
    }

    fun checkModels() {
        _state.update {
            it.copy(
                sttModelReady = sttEngine.isModelDownloaded(),
                llmModelReady = llmEngine.isModelDownloaded(),
                sttPartialExists = hasPartialFile(sttEngine.modelDir),
                llmPartialExists = hasPartialFile(llmEngine.modelDir)
            )
        }
    }

    private fun hasPartialFile(dir: File): Boolean =
        dir.exists() && dir.listFiles()?.any { it.name.endsWith(".part") } == true

    fun downloadSttModel(url: String) {
        viewModelScope.launch {
            _state.update { it.copy(isDownloading = true, error = null) }
            try {
                downloadFile(url, sttEngine.modelDir) { progress ->
                    _state.update { it.copy(sttDownloadProgress = progress) }
                }
                _state.update { it.copy(sttModelReady = true, sttPartialExists = false, isDownloading = false) }
                sttEngine.init()
            } catch (e: Exception) {
                _state.update { it.copy(isDownloading = false, sttPartialExists = hasPartialFile(sttEngine.modelDir), error = e.message) }
            }
        }
    }

    fun downloadLlmModel(url: String) {
        viewModelScope.launch {
            _state.update { it.copy(isDownloading = true, error = null) }
            try {
                downloadFile(url, llmEngine.modelDir) { progress ->
                    _state.update { it.copy(llmDownloadProgress = progress) }
                }
                _state.update { it.copy(llmModelReady = true, llmPartialExists = false, isDownloading = false) }
                llmEngine.init()
            } catch (e: Exception) {
                _state.update { it.copy(isDownloading = false, llmPartialExists = hasPartialFile(llmEngine.modelDir), error = e.message) }
            }
        }
    }

    fun deleteSttModel() {
        sttEngine.release()
        sttEngine.modelDir.deleteRecursively()
        _state.update { it.copy(sttModelReady = false, sttPartialExists = false, sttDownloadProgress = 0f) }
    }

    fun deleteLlmModel() {
        llmEngine.release()
        llmEngine.modelDir.deleteRecursively()
        _state.update { it.copy(llmModelReady = false, llmPartialExists = false, llmDownloadProgress = 0f) }
    }

    private suspend fun downloadFile(
        urlStr: String,
        targetDir: File,
        onProgress: (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        targetDir.mkdirs()
        val fileName = urlStr.substringAfterLast("/")
        val partFile = File(targetDir, "$fileName.part")
        val finalFile = File(targetDir, fileName)
        val existingSize = if (partFile.exists()) partFile.length() else 0L

        val connection = URL(urlStr).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 30_000
            connection.readTimeout = 30_000
            if (existingSize > 0) {
                connection.setRequestProperty("Range", "bytes=$existingSize-")
            }
            connection.connect()

            val responseCode = connection.responseCode
            val append: Boolean
            val totalSize: Long

            when (responseCode) {
                HttpURLConnection.HTTP_PARTIAL -> {
                    append = true
                    val contentLength = connection.contentLengthLong
                    totalSize = if (contentLength > 0) existingSize + contentLength else -1L
                }
                HttpURLConnection.HTTP_OK -> {
                    append = false
                    totalSize = connection.contentLengthLong
                }
                else -> throw IllegalStateException("HTTP $responseCode")
            }

            var downloaded = if (append) existingSize else 0L
            if (append && totalSize > 0) onProgress(downloaded.toFloat() / totalSize)

            connection.inputStream.buffered().use { input ->
                java.io.FileOutputStream(partFile, append).buffered().use { output ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalSize > 0) onProgress(downloaded.toFloat() / totalSize)
                    }
                }
            }

            partFile.renameTo(finalFile)
            onProgress(1f)
        } finally {
            connection.disconnect()
        }
    }
}
