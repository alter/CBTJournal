package com.alter.cbtjournal.presentation.navigation

import kotlinx.serialization.Serializable

sealed interface NavKey {
    @Serializable
    data object Entries : NavKey

    @Serializable
    data class EntryDetail(val entryId: Long) : NavKey

    @Serializable
    data class EditEntry(val entryId: Long?) : NavKey

    @Serializable
    data object Dictation : NavKey

    @Serializable
    data class TherapySession(val entryId: Long) : NavKey

    @Serializable
    data object Export : NavKey

    @Serializable
    data object Settings : NavKey

    @Serializable
    data object ModelSetup : NavKey
}
