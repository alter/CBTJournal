package com.alter.cbtjournal.presentation.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditEntryScreen(
    onBack: () -> Unit,
    viewModel: EditEntryViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.saved) {
        if (state.saved) {
            viewModel.onSavedConsumed()
            onBack()
        }
    }

    LaunchedEffect(state.error) {
        state.error?.let { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.entryId != null) "Редактирование" else "Новая запись") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!state.isLoading && !state.isSaving) {
                FloatingActionButton(
                    onClick = { viewModel.save() },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Сохранить")
                }
            }
        }
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
        } else Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = state.situation,
                onValueChange = viewModel::onSituationChanged,
                label = { Text("Ситуация") },
                placeholder = { Text("Кто, что, когда, где — что произошло?") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            SectionHeader("Эмоции")
            state.emotions.forEachIndexed { index, emotion ->
                ItemRow(
                    text = "${emotion.name} — ${emotion.intensityBefore}%",
                    onRemove = { viewModel.onRemoveEmotion(index) }
                )
            }
            AddEmotionRow(onAdd = viewModel::onAddEmotion)

            SectionHeader("Автоматические мысли")
            state.automaticThoughts.forEachIndexed { index, thought ->
                ItemRow(
                    text = "${if (thought.isHotThought) "🔥 " else ""}${thought.text} (${thought.beliefRatingBefore}%)",
                    onRemove = { viewModel.onRemoveThought(index) }
                )
            }
            AddThoughtRow(onAdd = viewModel::onAddThought)

            SectionHeader("Доказательства ЗА горячую мысль")
            state.evidenceFor.forEachIndexed { index, text ->
                ItemRow(text = text, onRemove = { viewModel.onRemoveEvidenceFor(index) })
            }
            AddStringRow(placeholder = "Добавить доказательство за", onAdd = viewModel::onAddEvidenceFor)

            SectionHeader("Доказательства ПРОТИВ")
            state.evidenceAgainst.forEachIndexed { index, text ->
                ItemRow(text = text, onRemove = { viewModel.onRemoveEvidenceAgainst(index) })
            }
            AddStringRow(placeholder = "Добавить доказательство против", onAdd = viewModel::onAddEvidenceAgainst)

            SectionHeader("Альтернативные мысли")
            state.alternativeThoughts.forEachIndexed { index, thought ->
                ItemRow(
                    text = "${thought.text} (${thought.beliefRating}%)",
                    onRemove = { viewModel.onRemoveAlternativeThought(index) }
                )
            }
            AddAlternativeThoughtRow(onAdd = viewModel::onAddAlternativeThought)

            OutlinedTextField(
                value = state.outcomeNotes ?: "",
                onValueChange = viewModel::onOutcomeNotesChanged,
                label = { Text("Заметки о результате") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun ItemRow(text: String, onRemove: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        IconButton(onClick = onRemove) {
            Icon(Icons.Default.Close, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun AddEmotionRow(onAdd: (String, Int) -> Unit) {
    var name by remember { mutableStateOf("") }
    var intensity by remember { mutableFloatStateOf(50f) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Эмоция") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${intensity.toInt()}%", modifier = Modifier.width(48.dp))
                Slider(
                    value = intensity,
                    onValueChange = { intensity = it },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    if (name.isNotBlank()) { onAdd(name, intensity.toInt()); name = ""; intensity = 50f }
                }) { Icon(Icons.Default.Add, contentDescription = "Добавить") }
            }
        }
    }
}

@Composable
private fun AddThoughtRow(onAdd: (String, Boolean, Int) -> Unit) {
    var text by remember { mutableStateOf("") }
    var isHot by remember { mutableStateOf(false) }
    var belief by remember { mutableFloatStateOf(50f) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Мысль") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = isHot, onCheckedChange = { isHot = it })
                Text("Горячая мысль")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${belief.toInt()}%", modifier = Modifier.width(48.dp))
                Slider(
                    value = belief,
                    onValueChange = { belief = it },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    if (text.isNotBlank()) { onAdd(text, isHot, belief.toInt()); text = ""; isHot = false; belief = 50f }
                }) { Icon(Icons.Default.Add, contentDescription = "Добавить") }
            }
        }
    }
}

@Composable
private fun AddStringRow(placeholder: String, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(placeholder) },
            modifier = Modifier.weight(1f),
            singleLine = true
        )
        IconButton(onClick = {
            if (text.isNotBlank()) { onAdd(text); text = "" }
        }) { Icon(Icons.Default.Add, contentDescription = "Добавить") }
    }
}

@Composable
private fun AddAlternativeThoughtRow(onAdd: (String, Int) -> Unit) {
    var text by remember { mutableStateOf("") }
    var belief by remember { mutableFloatStateOf(50f) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Альтернативная мысль") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${belief.toInt()}%", modifier = Modifier.width(48.dp))
                Slider(
                    value = belief,
                    onValueChange = { belief = it },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    if (text.isNotBlank()) { onAdd(text, belief.toInt()); text = ""; belief = 50f }
                }) { Icon(Icons.Default.Add, contentDescription = "Добавить") }
            }
        }
    }
}
