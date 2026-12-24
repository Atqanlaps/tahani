package com.tahani.islamia.data

import androidx.room.Entity
import androidx.room.PrimaryKey

data class Occasion(val id: String, val title: String, val subtitle: String, val emoji: String, val start: Long, val end: Long, val accent: Long) {
    val color: Int get() = accent.toInt()
}

data class GreetingMessage(val id: String, val occasionId: String, val text: String, val length: String)

@Entity(tableName = "cards")
data class SavedCard(
    @PrimaryKey val id: String,
    val occasionId: String,
    val occasionTitle: String,
    val message: String,
    val sender: String,
    val recipient: String,
    val signature: String,
    val background: Int,
    val textColor: Int,
    val font: String,
    val fontSize: Float,
    val alignment: String,
    val textPosition: Float,
    val lineSpacing: Float,
    val decorations: Boolean,
    val senderFirst: Boolean,
    val favorite: Boolean,
    val updatedAt: Long
)

data class EditorState(
    val id: String = "",
    val occasionId: String = "friday",
    val occasionTitle: String = "تهاني يوم الجمعة",
    val message: String = "جمعة مباركة\nأسأل الله أن يملأ قلوبكم نوراً وأيامكم سعادة",
    val sender: String = "",
    val recipient: String = "",
    val signature: String = "",
    val background: Int = 0,
    val textColor: Int = 0xFFFFF7E8.toInt(),
    val font: String = "تجوّل",
    val fontSize: Float = 27f,
    val alignment: String = "وسط",
    val textPosition: Float = .52f,
    val lineSpacing: Float = 1.2f,
    val decorations: Boolean = true,
    val senderFirst: Boolean = false
) {
    fun fullText(): String = buildString {
        if (recipient.isNotBlank()) append("إلى ").append(recipient.trim()).append("\n\n")
        if (senderFirst && sender.isNotBlank()) append("من ").append(sender.trim()).append("\n\n")
        append(message.trim())
        if (!senderFirst && sender.isNotBlank()) append("\n\n").append("من ").append(sender.trim())
    }
}
