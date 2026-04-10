package com.alter.cbtjournal.domain.model

data class ActionItem(
    val id: Long = 0,
    val description: String,
    val dueDate: Long? = null,
    val isCompleted: Boolean = false
)
