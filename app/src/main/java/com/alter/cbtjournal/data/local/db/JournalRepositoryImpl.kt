package com.alter.cbtjournal.data.local.db

import androidx.room.withTransaction
import com.alter.cbtjournal.data.local.db.dao.ActionItemDao
import com.alter.cbtjournal.data.local.db.dao.AutomaticThoughtDao
import com.alter.cbtjournal.data.local.db.dao.EmotionDao
import com.alter.cbtjournal.data.local.db.dao.JournalEntryDao
import com.alter.cbtjournal.data.local.db.dao.TherapySessionDao
import com.alter.cbtjournal.data.local.db.entity.AutomaticThoughtEntity
import com.alter.cbtjournal.data.local.db.entity.EmotionEntity
import com.alter.cbtjournal.data.local.db.entity.JournalEntryEntity
import com.alter.cbtjournal.data.local.db.entity.TherapySessionEntity
import com.alter.cbtjournal.data.local.db.entity.ActionItemEntity
import com.alter.cbtjournal.domain.model.ActionItem
import com.alter.cbtjournal.domain.model.AlternativeThought
import com.alter.cbtjournal.domain.model.AutomaticThought
import com.alter.cbtjournal.domain.model.CognitiveDistortion
import com.alter.cbtjournal.domain.model.Emotion
import com.alter.cbtjournal.domain.model.EntryPhase
import com.alter.cbtjournal.domain.model.JournalEntry
import com.alter.cbtjournal.domain.model.TherapySession
import com.alter.cbtjournal.domain.repository.JournalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

class JournalRepositoryImpl @Inject constructor(
    private val db: CbtDatabase,
    private val entryDao: JournalEntryDao,
    private val emotionDao: EmotionDao,
    private val thoughtDao: AutomaticThoughtDao,
    private val sessionDao: TherapySessionDao,
    private val actionItemDao: ActionItemDao
) : JournalRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override fun getAllEntries(): Flow<List<JournalEntry>> =
        entryDao.getAllEntries().map { entities -> entities.map { loadFullEntry(it) } }

    override fun getEntriesByPhase(phase: String): Flow<List<JournalEntry>> =
        entryDao.getEntriesByPhase(phase).map { entities -> entities.map { loadFullEntry(it) } }

    override suspend fun getEntryById(id: Long): JournalEntry? =
        entryDao.getEntryById(id)?.let { loadFullEntry(it) }

    override suspend fun getAllEntryIds(): List<Long> = entryDao.getAllEntryIds()

    override suspend fun createEntry(entry: JournalEntry): Long = db.withTransaction {
        val entryId = entryDao.insertEntry(entry.toEntity())
        saveRelatedEntities(entryId, entry)
        entry.therapySession?.let { session ->
            val sessionId = sessionDao.insertSession(session.toEntity(entryId))
            actionItemDao.insertActionItems(session.actionItems.map { it.toEntity(sessionId) })
        }
        entryId
    }

    override suspend fun updateEntry(entry: JournalEntry) = db.withTransaction {
        entryDao.updateEntry(entry.toEntity())
        emotionDao.deleteEmotionsByEntryId(entry.id)
        thoughtDao.deleteThoughtsByEntryId(entry.id)
        saveRelatedEntities(entry.id, entry)

        val existing = sessionDao.getSessionByEntryId(entry.id)
        if (entry.therapySession == null) {
            if (existing != null) {
                actionItemDao.deleteActionItemsBySessionId(existing.id)
                sessionDao.deleteSessionByEntryId(entry.id)
            }
        } else {
            val session = entry.therapySession
            if (existing != null) {
                val sessionEntity = session.toEntity(entry.id).copy(id = existing.id)
                sessionDao.updateSession(sessionEntity)
                actionItemDao.deleteActionItemsBySessionId(existing.id)
                actionItemDao.insertActionItems(session.actionItems.map { it.toEntity(existing.id) })
            } else {
                val sessionId = sessionDao.insertSession(session.toEntity(entry.id))
                actionItemDao.insertActionItems(session.actionItems.map { it.toEntity(sessionId) })
            }
        }
    }

    override suspend fun deleteEntry(id: Long) = entryDao.deleteEntryById(id)

    override suspend fun getEntriesByDateRange(startDate: Long, endDate: Long): List<JournalEntry> =
        entryDao.getEntriesByDateRange(startDate, endDate).map { loadFullEntry(it) }

    private suspend fun saveRelatedEntities(entryId: Long, entry: JournalEntry) {
        emotionDao.insertEmotions(entry.emotions.map { it.toEntity(entryId) })
        thoughtDao.insertThoughts(entry.automaticThoughts.map { it.toEntity(entryId) })
    }

    private suspend fun loadFullEntry(entity: JournalEntryEntity): JournalEntry {
        val emotions = emotionDao.getEmotionsByEntryId(entity.id).map { it.toDomain() }
        val thoughts = thoughtDao.getThoughtsByEntryId(entity.id).map { it.toDomain() }
        val session = sessionDao.getSessionByEntryId(entity.id)?.let { sessionEntity ->
            val actions = actionItemDao.getActionItemsBySessionId(sessionEntity.id).map { it.toDomain() }
            sessionEntity.toDomain(actions)
        }

        return JournalEntry(
            id = entity.id,
            situationDate = entity.situationDate,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt,
            situation = entity.situation,
            rawDictation = entity.rawDictation,
            phase = EntryPhase.entries.find { it.name == entity.phase } ?: EntryPhase.DRAFT,
            emotions = emotions,
            automaticThoughts = thoughts,
            evidenceFor = runCatching { json.decodeFromString<List<String>>(entity.evidenceFor) }.getOrDefault(emptyList()),
            evidenceAgainst = runCatching { json.decodeFromString<List<String>>(entity.evidenceAgainst) }.getOrDefault(emptyList()),
            alternativeThoughts = runCatching { json.decodeFromString<List<AlternativeThought>>(entity.alternativeThoughts) }.getOrDefault(emptyList()),
            outcomeEmotions = runCatching { json.decodeFromString<List<Emotion>>(entity.outcomeEmotions) }.getOrDefault(emptyList()),
            outcomeNotes = entity.outcomeNotes,
            therapySession = session
        )
    }

    private fun JournalEntry.toEntity() = JournalEntryEntity(
        id = id,
        situationDate = situationDate,
        createdAt = createdAt,
        updatedAt = updatedAt,
        situation = situation,
        rawDictation = rawDictation,
        phase = phase.name,
        evidenceFor = json.encodeToString(evidenceFor),
        evidenceAgainst = json.encodeToString(evidenceAgainst),
        alternativeThoughts = json.encodeToString(alternativeThoughts),
        outcomeEmotions = json.encodeToString(outcomeEmotions),
        outcomeNotes = outcomeNotes
    )

    private fun Emotion.toEntity(entryId: Long) = EmotionEntity(
        id = id, entryId = entryId, name = name,
        intensityBefore = intensityBefore, intensityAfter = intensityAfter
    )

    private fun EmotionEntity.toDomain() = Emotion(
        id = id, name = name,
        intensityBefore = intensityBefore, intensityAfter = intensityAfter
    )

    private fun AutomaticThought.toEntity(entryId: Long) = AutomaticThoughtEntity(
        id = id, entryId = entryId, text = text,
        isHotThought = isHotThought, beliefRatingBefore = beliefRatingBefore,
        beliefRatingAfter = beliefRatingAfter
    )

    private fun AutomaticThoughtEntity.toDomain() = AutomaticThought(
        id = id, text = text, isHotThought = isHotThought,
        beliefRatingBefore = beliefRatingBefore, beliefRatingAfter = beliefRatingAfter
    )

    private fun TherapySession.toEntity(entryId: Long) = TherapySessionEntity(
        id = id, entryId = entryId, sessionDate = sessionDate,
        therapistNotes = therapistNotes,
        cognitiveDistortions = json.encodeToString(cognitiveDistortions.map { it.name }),
        revisedThoughts = revisedThoughts,
        behavioralExperiments = behavioralExperiments,
        keyInsights = keyInsights
    )

    private fun TherapySessionEntity.toDomain(actions: List<ActionItem>) = TherapySession(
        id = id, sessionDate = sessionDate, therapistNotes = therapistNotes,
        cognitiveDistortions = runCatching { json.decodeFromString<List<String>>(cognitiveDistortions) }.getOrDefault(emptyList())
            .mapNotNull { name -> CognitiveDistortion.entries.find { it.name == name } },
        revisedThoughts = revisedThoughts,
        behavioralExperiments = behavioralExperiments,
        keyInsights = keyInsights,
        actionItems = actions
    )

    private fun ActionItem.toEntity(sessionId: Long) = ActionItemEntity(
        id = id, sessionId = sessionId, description = description,
        dueDate = dueDate, isCompleted = isCompleted
    )

    private fun ActionItemEntity.toDomain() = ActionItem(
        id = id, description = description, dueDate = dueDate, isCompleted = isCompleted
    )
}
