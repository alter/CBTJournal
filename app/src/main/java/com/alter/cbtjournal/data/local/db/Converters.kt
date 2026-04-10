package com.alter.cbtjournal.data.local.db

import androidx.room.TypeConverter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromStringList(value: String): List<String> =
        try { json.decodeFromString(value) } catch (_: Exception) { emptyList() }

    @TypeConverter
    fun toStringList(list: List<String>): String =
        json.encodeToString(list)
}
