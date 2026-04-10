package com.alter.cbtjournal.domain.model

data class TherapySession(
    val id: Long = 0,
    val sessionDate: Long,
    val therapistNotes: String = "",
    val cognitiveDistortions: List<CognitiveDistortion> = emptyList(),
    val revisedThoughts: String? = null,
    val behavioralExperiments: String? = null,
    val keyInsights: String? = null,
    val actionItems: List<ActionItem> = emptyList()
)
