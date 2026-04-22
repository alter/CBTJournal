package com.alter.cbtjournal.presentation.dictation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.alter.cbtjournal.presentation.common.DebugErrorDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictationScreen(
    onBack: () -> Unit,
    onEntrySaved: (Long) -> Unit,
    onNavigateToSetup: () -> Unit,
    viewModel: DictationViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            viewModel.toggleRecording()
        }
    }

    LaunchedEffect(state.savedEntryId, state.parseError) {
        val id = state.savedEntryId
        if (id != null && state.parseError == null) {
            viewModel.onSavedConsumed()
            onEntrySaved(id)
        }
    }

    state.parseError?.let { error ->
        DebugErrorDialog(
            title = "Ошибка анализа",
            summary = error,
            debugDump = state.parseDebugDump,
            onDismiss = { viewModel.onParseErrorDismissed() }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Диктовка") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!hasAudioPermission) {
                Text(
                    "Для записи голоса необходимо разрешение на использование микрофона",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (state.isRecording) {
                Text(
                    "Говорите...",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Text(
                    "Нажмите на микрофон и расскажите о ситуации",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            val displayText = if (state.isRecording) state.partialText else state.finalText
            OutlinedTextField(
                value = displayText,
                onValueChange = { if (!state.isRecording) viewModel.onTextChanged(it) },
                label = { Text("Распознанный текст") },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                readOnly = state.isRecording,
                minLines = 5
            )

            val fabColor by animateColorAsState(
                targetValue = when {
                    !hasAudioPermission -> MaterialTheme.colorScheme.surfaceVariant
                    state.isRecording -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                },
                label = "fab_color"
            )

            FloatingActionButton(
                onClick = {
                    if (!hasAudioPermission) {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        viewModel.toggleRecording()
                    }
                },
                containerColor = fabColor,
                modifier = Modifier.size(72.dp)
            ) {
                Icon(
                    imageVector = when {
                        !hasAudioPermission -> Icons.Default.MicOff
                        state.isRecording -> Icons.Default.Stop
                        else -> Icons.Default.Mic
                    },
                    contentDescription = when {
                        !hasAudioPermission -> "Нет разрешения"
                        state.isRecording -> "Остановить"
                        else -> "Записать"
                    },
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (state.isProcessing) {
                CircularProgressIndicator()
                Text(state.llmProgress.ifBlank { "Анализ текста..." })
            } else if (!state.isRecording && displayText.isNotBlank()) {
                if (state.isLlmReady) {
                    Button(
                        onClick = { viewModel.processAndSave() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Структурировать и сохранить")
                    }
                } else if (state.isLlmInitializing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.padding(start = 8.dp))
                        Text("Загрузка модели...", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Text(
                        "Модель анализа не загружена. Скачайте её в настройках для автоматического структурирования.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onNavigateToSetup,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Перейти в настройки")
                    }
                }
                OutlinedButton(
                    onClick = { viewModel.saveAsDraft() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Сохранить как черновик")
                }
            }
        }
    }
}
