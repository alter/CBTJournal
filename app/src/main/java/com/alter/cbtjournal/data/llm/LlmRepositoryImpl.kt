package com.alter.cbtjournal.data.llm

import android.app.Application
import com.alter.cbtjournal.data.download.ModelDownloadService
import com.alter.cbtjournal.data.settings.DownloadPreferences
import com.alter.cbtjournal.domain.repository.LlmRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LlmRepositoryImpl @Inject constructor(
    private val application: Application,
    private val engine: LlamaEngine,
    private val promptBuilder: CbtPromptBuilder,
    private val lifecycleManager: LlmLifecycleManager,
    private val downloadPreferences: DownloadPreferences
) : LlmRepository {

    override val modelStatus: StateFlow<LlmModelStatus> = lifecycleManager.status

    override val generationProgress: Flow<String> = engine.progress

    override fun requestDownload() {
        if (downloadPreferences.wifiOnlyDownload && !downloadPreferences.isOnWifi()) {
            throw IllegalStateException("Для скачивания требуется Wi-Fi. Отключите ограничение в настройках.")
        }
        ModelDownloadService.start(application, LlmModelConfig.DOWNLOAD_URL, LlmModelConfig.modelDir)
    }

    override fun requestDelete() {
        lifecycleManager.releaseBlocking()
        LlmModelConfig.modelDir.deleteRecursively()
    }

    override suspend fun structureText(rawText: String): String =
        engine.generate(promptBuilder.systemPrompt, promptBuilder.buildUserPrompt(rawText))
}
