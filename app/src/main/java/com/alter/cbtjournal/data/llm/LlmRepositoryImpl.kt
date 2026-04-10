package com.alter.cbtjournal.data.llm

import com.alter.cbtjournal.domain.repository.LlmRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LlmRepositoryImpl @Inject constructor(
    private val engine: LlamaEngine,
    private val promptBuilder: CbtPromptBuilder
) : LlmRepository {

    override val isModelReady: Flow<Boolean> = engine.isReady

    override val generationProgress: Flow<String> = engine.progress

    override suspend fun initModel() = engine.init()

    override suspend fun structureText(rawText: String): String =
        engine.generate(promptBuilder.systemPrompt, promptBuilder.buildUserPrompt(rawText))

    override fun release() = engine.release()
}
