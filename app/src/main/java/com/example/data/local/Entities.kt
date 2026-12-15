package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.remote.SearchSource
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["conversationId"])]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val conversationId: Long,
    val role: String, // "user" or "assistant"
    val content: String,
    val imageDataUri: String? = null,
    val modelId: String? = null,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val sourcesJson: String? = null
)

object SearchSourceCodec {
    fun encode(sources: List<SearchSource>): String? {
        if (sources.isEmpty()) return null
        val arr = JSONArray()
        sources.forEach { src ->
            if (src.url.isNotBlank()) {
                arr.put(
                    JSONObject().apply {
                        put("title", src.title)
                        put("url", src.url)
                        put("content", src.content.take(300))
                    }
                )
            }
        }
        return if (arr.length() == 0) null else arr.toString()
    }

    fun decode(raw: String?): List<SearchSource> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url", "").trim()
                    if (url.isNotEmpty()) {
                        add(
                            SearchSource(
                                title = obj.optString("title", url),
                                url = url,
                                content = obj.optString("content", "")
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
