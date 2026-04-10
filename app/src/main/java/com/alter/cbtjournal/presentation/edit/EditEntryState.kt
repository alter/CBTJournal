package com.alter.cbtjournal.presentation.edit

import com.alter.cbtjournal.domain.model.AlternativeThought
import com.alter.cbtjournal.domain.model.AutomaticThought
import com.alter.cbtjournal.domain.model.Emotion
import com.alter.cbtjournal.domain.model.EntryPhase

data class EditEntryState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val entryId: Long? = null,
    val situationDate: Long = System.currentTimeMillis(),
    val situation: String = "",
    val rawDictation: String = "",
    val phase: EntryPhase = EntryPhase.DRAFT,
    val emotions: List<Emotion> = emptyList(),
    val automaticThoughts: List<AutomaticThought> = emptyList(),
    val evidenceFor: List<String> = emptyList(),
    val evidenceAgainst: List<String> = emptyList(),
    val alternativeThoughts: List<AlternativeThought> = emptyList(),
    val outcomeNotes: String? = null,
    val saved: Boolean = false,
    val error: String? = null
)
