package com.alter.cbtjournal

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Environment
import com.alter.cbtjournal.data.download.ModelDownloadService
import com.alter.cbtjournal.data.llm.LlmLifecycleManager
import com.alter.cbtjournal.data.llm.LlmModelConfig
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import javax.inject.Inject

@HiltAndroidApp
class CbtJournalApp : Application() {

    @Inject lateinit var lifecycleManager: LlmLifecycleManager

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        LlmModelConfig.init(this)
    }

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            ModelDownloadService.CHANNEL_ID,
            "Скачивание моделей",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        migrateModelsToAppStorage()
    }

    private fun migrateModelsToAppStorage() {
        val newBase = LlmModelConfig.modelsBaseDir
        val oldBases = listOfNotNull(
            try { File(Environment.getExternalStorageDirectory(), "CBTJournal/models") } catch (_: Exception) { null }
        )

        for (oldBase in oldBases) {
            for (dirName in listOf("llm-model")) {
                val oldDir = File(oldBase, dirName)
                if (!oldDir.exists() || oldDir.listFiles().isNullOrEmpty()) continue
                val newDir = File(newBase, dirName)
                if (newDir.exists() && newDir.listFiles()?.any { it.extension == "gguf" } == true) continue
                try {
                    newDir.mkdirs()
                    oldDir.listFiles()?.forEach { file ->
                        val target = File(newDir, file.name)
                        file.renameTo(target)
                    }
                    oldDir.delete()
                    oldBase.delete()
                } catch (_: Exception) {
                }
            }
        }
    }
}
