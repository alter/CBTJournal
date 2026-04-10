package com.alter.cbtjournal.presentation.therapy

import com.alter.cbtjournal.domain.model.ActionItem
import com.alter.cbtjournal.domain.model.CognitiveDistortion

data class TherapySessionState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val entryId: Long = 0,
    val sessionDate: Long = System.currentTimeMillis(),
    val therapistNotes: String = "",
    val selectedDistortions: Set<CognitiveDistortion> = emptySet(),
    val revisedThoughts: String = "",
    val behavioralExperiments: String = "",
    val keyInsights: String = "",
    val actionItems: List<ActionItem> = emptyList(),
    val saved: Boolean = false,
    val error: String? = null
)
