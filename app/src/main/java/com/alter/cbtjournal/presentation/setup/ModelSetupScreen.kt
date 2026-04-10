package com.alter.cbtjournal.presentation.setup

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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun ModelSetupScreen(
    onComplete: () -> Unit,
    viewModel: ModelSetupViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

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
                "Для работы приложения необходимо скачать модели распознавания речи и анализа текста.",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(8.dp))

            ModelCard(
                title = "Распознавание речи (STT)",
                description = "sherpa-onnx NeMo CTC, русский язык",
                size = "191 МБ",
                isReady = state.sttModelReady,
                hasPartial = state.sttPartialExists,
                progress = state.sttDownloadProgress,
                isDownloading = state.isDownloading,
                onDownload = {
                    viewModel.downloadSttModel(
                        "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-ctc-giga-am-russian-2024-10-24.tar.bz2"
                    )
                },
                onDelete = { viewModel.deleteSttModel() }
            )

            ModelCard(
                title = "Анализ текста (LLM)",
                description = "Qwen3-4B Q4_K_M для структурирования КПТ-записей",
                size = "2.3 ГБ",
                isReady = state.llmModelReady,
                hasPartial = state.llmPartialExists,
                progress = state.llmDownloadProgress,
                isDownloading = state.isDownloading,
                onDownload = {
                    viewModel.downloadLlmModel(
                        "https://huggingface.co/Qwen/Qwen3-4B-GGUF/resolve/main/Qwen3-4B-Q4_K_M.gguf"
                    )
                },
                onDelete = { viewModel.deleteLlmModel() }
            )

            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.weight(1f))

            if (state.sttModelReady && state.llmModelReady) {
                Button(onClick = onComplete, modifier = Modifier.fillMaxWidth()) {
                    Text("Продолжить")
                }
            }
        }
    }
}

@Composable
private fun ModelCard(
    title: String,
    description: String,
    size: String,
    isReady: Boolean,
    hasPartial: Boolean,
    progress: Float,
    isDownloading: Boolean,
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

            if (!isReady) {
                Spacer(modifier = Modifier.height(8.dp))
                if (isDownloading && progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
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
