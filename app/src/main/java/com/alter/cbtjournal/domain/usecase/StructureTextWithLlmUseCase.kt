package com.alter.cbtjournal.domain.usecase

import com.alter.cbtjournal.domain.repository.LlmRepository
import javax.inject.Inject

class StructureTextWithLlmUseCase @Inject constructor(
    private val llmRepository: LlmRepository
) {
    suspend operator fun invoke(rawText: String): String = llmRepository.structureText(rawText)
}
