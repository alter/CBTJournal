package com.alter.cbtjournal.presentation.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alter.cbtjournal.presentation.common.DebugErrorDialog
import com.alter.cbtjournal.domain.model.EntryPhase
import com.alter.cbtjournal.domain.model.JournalEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onTherapySession: (Long) -> Unit,
    viewModel: EntryDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Удалить запись?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.onDelete()
                    showDeleteDialog = false
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Отмена") }
            }
        )
    }

    state.analyzeError?.let { error ->
        DebugErrorDialog(
            title = "Ошибка анализа",
            summary = error,
            debugDump = state.analyzeDebugDump,
            onDismiss = { viewModel.onAnalyzeErrorDismissed() }
        )
    }

    LaunchedEffect(state.deleted) {
        if (state.deleted) {
            viewModel.onDeletedConsumed()
            onBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Запись") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.navigateToPrevious() },
                        enabled = state.hasPrevious
                    ) {
                        Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "Предыдущая")
                    }
                    IconButton(
                        onClick = { viewModel.navigateToNext() },
                        enabled = state.hasNext
                    ) {
                        Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "Следующая")
                    }
                    state.entry?.let { entry ->
                        IconButton(onClick = { onEdit(entry.id) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Редактировать")
                        }
                        IconButton(onClick = { onTherapySession(entry.id) }) {
                            Icon(Icons.Default.Psychology, contentDescription = "Сессия")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Удалить")
                        }
                    }
                }
            )
        }
    ) { padding ->
        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            state.entry == null -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { Text("Запись не найдена") }

            else -> state.entry?.let { entry ->
                EntryDetailContent(
                    entry = entry,
                    isLlmReady = state.isLlmReady,
                    isAnalyzing = state.isAnalyzing,
                    onAnalyze = { viewModel.analyzeWithLlm() },
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryDetailContent(
    entry: JournalEntry,
    isLlmReady: Boolean,
    isAnalyzing: Boolean,
    onAnalyze: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sdf = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("ru")) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = sdf.format(Date(entry.situationDate)),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Section("Ситуация") { Text(entry.situation, style = MaterialTheme.typography.bodyLarge) }

        if (entry.phase == EntryPhase.DRAFT) {
            if (isAnalyzing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.padding(start = 12.dp))
                    Text("Анализ текста...", style = MaterialTheme.typography.bodyMedium)
                }
            } else if (isLlmReady) {
                Button(
                    onClick = onAnalyze,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Проанализировать с помощью ИИ")
                }
            }
        }

        if (entry.emotions.isNotEmpty()) {
            Section("Эмоции") {
                entry.emotions.forEach { emotion ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(emotion.name)
                        Row {
                            Text("${emotion.intensityBefore}%", color = MaterialTheme.colorScheme.error)
                            emotion.intensityAfter?.let {
                                Text(" → $it%", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { emotion.intensityBefore / 100f },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)
                    )
                }
            }
        }

        if (entry.automaticThoughts.isNotEmpty()) {
            Section("Автоматические мысли") {
                entry.automaticThoughts.forEach { thought ->
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (thought.isHotThought) {
                                Text(
                                    "Горячая мысль",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(thought.text, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Вера: ${thought.beliefRatingBefore}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (entry.evidenceFor.isNotEmpty()) {
            Section("Доказательства ЗА") {
                entry.evidenceFor.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            }
        }

        if (entry.evidenceAgainst.isNotEmpty()) {
            Section("Доказательства ПРОТИВ") {
                entry.evidenceAgainst.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            }
        }

        if (entry.alternativeThoughts.isNotEmpty()) {
            Section("Альтернативные мысли") {
                entry.alternativeThoughts.forEach { thought ->
                    Text("• ${thought.text} (${thought.beliefRating}%)", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (entry.outcomeEmotions.isNotEmpty()) {
            Section("Результат") {
                entry.outcomeEmotions.forEach { emotion ->
                    Text("${emotion.name}: ${emotion.intensityBefore}%", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        entry.outcomeNotes?.let {
            Section("Заметки") { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }

        entry.therapySession?.let { session ->
            Section("Сессия с психологом (${sdf.format(Date(session.sessionDate))})") {
                if (session.therapistNotes.isNotBlank()) {
                    Text("Заметки терапевта:", style = MaterialTheme.typography.labelLarge)
                    Text(session.therapistNotes, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (session.cognitiveDistortions.isNotEmpty()) {
                    Text("Когнитивные искажения:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        session.cognitiveDistortions.forEach {
                            AssistChip(onClick = {}, label = { Text(it.displayName) })
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                session.keyInsights?.let {
                    Text("Ключевые инсайты:", style = MaterialTheme.typography.labelLarge)
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        content()
    }
}
