package com.alter.cbtjournal.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Emotion(
    val id: Long = 0,
    val name: String,
    val intensityBefore: Int,
    val intensityAfter: Int? = null
)
