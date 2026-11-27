package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val isFromUser: Boolean,
    val text: String,
    val modelLabel: String = "",
    val searchGrounded: Boolean = false,
    val sourcesEncoded: String = "",
    val isPlaceholder: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    fun decodedSources(): List<String> =
        sourcesEncoded.split("||").map { it.trim() }.filter { it.isNotEmpty() }
}
