package com.alter.cbtjournal.domain.model

data class AutomaticThought(
    val id: Long = 0,
    val text: String,
    val isHotThought: Boolean = false,
    val beliefRatingBefore: Int,
    val beliefRatingAfter: Int? = null
)
