package com.alter.cbtjournal.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class AlternativeThought(
    val text: String,
    val beliefRating: Int
)
