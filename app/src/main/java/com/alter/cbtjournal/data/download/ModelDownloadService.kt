package com.alter.cbtjournal.data.download

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

@AndroidEntryPoint
class ModelDownloadService : Service() {

    companion object {
        const val CHANNEL_ID = "model_download"
        private const val EXTRA_URL = "url"
        private const val EXTRA_TARGET_DIR = "target_dir"
        private const val NOTIFICATION_ID = 9001
        private const val MAX_RETRIES = 3
        private val RETRY_DELAYS_MS = longArrayOf(5_000L, 15_000L, 45_000L)

        fun start(context: Context, url: String, targetDir: File) {
            val intent = Intent(context, ModelDownloadService::class.java).apply {
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_TARGET_DIR, targetDir.absolutePath)
            }
            context.startForegroundService(intent)
        }
    }

    @Inject
    lateinit var downloadState: ModelDownloadState

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val url = intent?.getStringExtra(EXTRA_URL) ?: return stopAndReturn()
        val targetDirPath = intent.getStringExtra(EXTRA_TARGET_DIR) ?: return stopAndReturn()
        val targetDir = File(targetDirPath)

        startForeground(NOTIFICATION_ID, buildNotification("Скачивание...", 0, true))

        downloadState.updateLlm(DownloadProgress.Downloading(0f))

        downloadJob?.cancel()
        downloadJob = scope.launch {
            var lastError: Exception? = null
            for (attempt in 1..MAX_RETRIES) {
                try {
                    downloadFile(url, targetDir) { fraction, downloaded, total, speed ->
                        downloadState.updateLlm(DownloadProgress.Downloading(fraction, downloaded, total, speed))
                        updateNotification("Скачивание...", (fraction * 100).toInt(), true)
                    }
                    downloadState.updateLlm(DownloadProgress.Done)
                    updateNotification("Скачивание завершено", 100, false)
                    lastError = null
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    if (attempt < MAX_RETRIES) {
                        val delayMs = RETRY_DELAYS_MS[attempt - 1]
                        updateNotification("Повтор подключения... (попытка ${attempt + 1}/$MAX_RETRIES)", 0, true)
                        delay(delayMs)
                    }
                }
            }
            if (lastError != null) {
                downloadState.updateLlm(DownloadProgress.Error(lastError.message ?: "Ошибка скачивания"))
                updateNotification("Ошибка: ${lastError.message}", 0, false)
            }
            stopSelf()
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun stopAndReturn(): Int {
        stopSelf()
        return START_NOT_STICKY
    }

    private fun buildNotification(text: String, progress: Int, ongoing: Boolean): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("CBT Journal")
            .setContentText(text)
            .setProgress(100, progress, progress == 0 && ongoing)
            .setOngoing(ongoing)
            .setSilent(true)
            .build()

    private fun updateNotification(text: String, progress: Int, ongoing: Boolean) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(text, progress, ongoing))
    }

    private fun downloadFile(
        urlStr: String,
        targetDir: File,
        onProgress: (Float, Long, Long, Long) -> Unit
    ) {
        targetDir.mkdirs()
        val fileName = urlStr.substringAfterLast("/")
        val partFile = File(targetDir, "$fileName.part")
        val finalFile = File(targetDir, fileName)
        val existingSize = if (partFile.exists()) partFile.length() else 0L

        val connection = URL(urlStr).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 30_000
            connection.readTimeout = 15_000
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
            val speedWindowMs = 5_000L
            val speedSamples = ArrayDeque<Pair<Long, Long>>()
            var lastReportTime = 0L

            fun calcSpeed(): Long {
                val now = System.currentTimeMillis()
                while (speedSamples.isNotEmpty() && now - speedSamples.first().first > speedWindowMs) {
                    speedSamples.removeFirst()
                }
                if (speedSamples.size < 2) return 0L
                val oldest = speedSamples.first()
                val elapsed = now - oldest.first
                if (elapsed <= 0) return 0L
                return (downloaded - oldest.second) * 1000 / elapsed
            }

            fun reportProgress() {
                val now = System.currentTimeMillis()
                if (now - lastReportTime < 500) return
                lastReportTime = now
                speedSamples.addLast(now to downloaded)
                val fraction = if (totalSize > 0) downloaded.toFloat() / totalSize else 0f
                onProgress(fraction, downloaded, totalSize, calcSpeed())
            }

            if (append && totalSize > 0) reportProgress()

            connection.inputStream.buffered().use { input ->
                FileOutputStream(partFile, append).buffered().use { output ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        reportProgress()
                    }
                }
            }

            if (totalSize > 0 && partFile.length() != totalSize) {
                partFile.delete()
                throw IllegalStateException("Размер файла не совпадает: ожидалось $totalSize, получено ${partFile.length()}")
            }

            if (!partFile.renameTo(finalFile)) {
                throw IllegalStateException("Не удалось переименовать файл: ${partFile.name}")
            }

            onProgress(1f, totalSize, totalSize, 0L)
        } finally {
            connection.disconnect()
        }
    }
}
