package com.alter.cbtjournal.domain.model

data class JournalEntry(
    val id: Long = 0,
    val situationDate: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val situation: String,
    val rawDictation: String = "",
    val phase: EntryPhase = EntryPhase.DRAFT,
    val emotions: List<Emotion> = emptyList(),
    val automaticThoughts: List<AutomaticThought> = emptyList(),
    val evidenceFor: List<String> = emptyList(),
    val evidenceAgainst: List<String> = emptyList(),
    val alternativeThoughts: List<AlternativeThought> = emptyList(),
    val outcomeEmotions: List<Emotion> = emptyList(),
    val outcomeNotes: String? = null,
    val therapySession: TherapySession? = null
)
