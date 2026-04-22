package com.alter.cbtjournal.presentation.setup

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alter.cbtjournal.data.llm.LlmModelConfig

@Composable
fun ModelSetupScreen(
    onComplete: () -> Unit,
    viewModel: ModelSetupViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var pendingDownload by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        pendingDownload?.invoke()
        pendingDownload = null
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        pendingDownload?.invoke()
        pendingDownload = null
    }

    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) pendingDownload?.invoke()
        pendingDownload = null
    }

    fun hasStorageAccess(): Boolean = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Environment.isExternalStorageManager()
        else -> ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    val requestAndDownload: (() -> Unit) -> Unit = { download ->
        if (!hasStorageAccess()) {
            pendingDownload = download
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                storagePermissionLauncher.launch(intent)
            } else {
                legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingDownload = download
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            download()
        }
    }

    LaunchedEffect(state.error) {
        state.error?.let { error ->
            snackbarHostState.showSnackbar(error)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Настройка моделей", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Для анализа и структурирования КПТ-записей необходимо скачать модель. Распознавание речи использует встроенный сервис Android.",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(8.dp))

            ModelCard(
                title = "Анализ текста (LLM)",
                description = "${LlmModelConfig.MODEL_DISPLAY_NAME} для структурирования КПТ-записей",
                size = LlmModelConfig.MODEL_SIZE_DISPLAY,
                statusInfo = state.llmLoadInfo,
                isReady = state.llmModelReady,
                hasPartial = state.llmPartialExists,
                progress = state.llmDownloadProgress,
                downloadedBytes = state.llmDownloadedBytes,
                totalBytes = state.llmTotalBytes,
                speedBytesPerSec = state.llmSpeedBytesPerSec,
                isDownloading = state.llmIsDownloading,
                isInitializing = state.llmIsInitializing,
                onDownload = {
                    requestAndDownload {
                        viewModel.downloadLlmModel()
                    }
                },
                onDelete = { viewModel.deleteLlmModel() }
            )

            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.weight(1f))

            if (state.llmModelReady) {
                Button(onClick = onComplete, modifier = Modifier.fillMaxWidth()) {
                    Text("Продолжить")
                }
            }
        }
    }
}

@Composable
private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 Б"
    val gb = bytes / 1_073_741_824.0
    return if (gb >= 0.1) "%.2f ГБ".format(gb) else "%.0f МБ".format(bytes / 1_048_576.0)
}

private fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0) return ""
    val mbps = bytesPerSec / 1_048_576.0
    return if (mbps >= 1.0) "%.1f МБ/с".format(mbps) else "%.0f КБ/с".format(bytesPerSec / 1024.0)
}

@Composable
private fun ModelCard(
    title: String,
    description: String,
    size: String,
    statusInfo: String = "",
    isReady: Boolean,
    hasPartial: Boolean,
    progress: Float,
    downloadedBytes: Long,
    totalBytes: Long,
    speedBytesPerSec: Long,
    isDownloading: Boolean,
    isInitializing: Boolean = false,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Удалить модель?") },
            text = { Text("Файлы модели будут удалены. Для повторного использования потребуется скачать заново.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteDialog = false
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Отмена") }
            }
        )
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (isReady) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Готово",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Размер: $size", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (statusInfo.isNotBlank()) {
                Text(statusInfo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }

            if (!isReady) {
                Spacer(modifier = Modifier.height(8.dp))
                if (isInitializing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text("Загрузка модели в память...", style = MaterialTheme.typography.labelSmall)
                } else if (isDownloading && progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    val sizeText = if (totalBytes > 0) "${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)}" else "${(progress * 100).toInt()}%"
                    val speedText = formatSpeed(speedBytesPerSec)
                    val statusText = if (speedText.isNotEmpty()) "$sizeText  •  $speedText" else sizeText
                    Text(statusText, style = MaterialTheme.typography.labelSmall)
                } else if (hasPartial) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = onDownload, enabled = !isDownloading) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Text("  Докачать")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(onClick = { showDeleteDialog = true }) {
                            Text("Удалить")
                        }
                    }
                } else {
                    Button(onClick = onDownload, enabled = !isDownloading) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Text("  Скачать")
                    }
                }
            }
        }
    }
}
