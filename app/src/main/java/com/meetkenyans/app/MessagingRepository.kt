
package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

private const val CHAT_MEDIA_BUCKET = "chat-media"

@Serializable
data class ChatMessage(
    val id: String,
    @SerialName("sender_id")
    val senderId: String,
    @SerialName("receiver_id")
    val receiverId: String,
    val content: String,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("read_at")
    val readAt: String? = null
)

@Serializable
data class SendMessageResult(
    val status: String,
    @SerialName("message_id")
    val messageId: String? = null,
    @SerialName("charged_coins")
    val chargedCoins: Int? = null,
    @SerialName("remaining_coins")
    val remainingCoins: Int? = null,
    @SerialName("required_coins")
    val requiredCoins: Int? = null
)

@Serializable
data class ChatMediaRecord(
    val id: String,
    @SerialName("sender_id")
    val senderId: String,
    @SerialName("receiver_id")
    val receiverId: String,
    @SerialName("media_type")
    val mediaType: String,
    @SerialName("object_path")
    val objectPath: String,
    val status: String,
    @SerialName("message_id")
    val messageId: String? = null,
    @SerialName("created_at")
    val createdAt: String
)

@Serializable
data class SendMediaResult(
    val status: String,
    @SerialName("media_id")
    val mediaId: String? = null,
    @SerialName("message_id")
    val messageId: String? = null,
    @SerialName("charged_coins")
    val chargedCoins: Int? = null,
    @SerialName("remaining_coins")
    val remainingCoins: Int? = null,
    @SerialName("required_coins")
    val requiredCoins: Int? = null
)

@Serializable
data class UnlockMediaResult(
    val status: String,
    @SerialName("charged_coins")
    val chargedCoins: Int? = null,
    @SerialName("remaining_coins")
    val remainingCoins: Int? = null,
    @SerialName("required_coins")
    val requiredCoins: Int? = null
)

class MessagingRepository {

    private val client = SupabaseClient.client

    private fun currentUserId(): String {
        return client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("You must be logged in.")
    }

    suspend fun sendMessage(
        receiverId: String,
        content: String,
        requestId: String = UUID.randomUUID().toString()
    ): SendMessageResult {
        val cleanContent = content.trim()

        require(receiverId.isNotBlank()) {
            "Recipient is required."
        }
        require(cleanContent.isNotBlank()) {
            "Message cannot be empty."
        }
        require(cleanContent.length <= 3000) {
            "Message is too long."
        }
        require(requestId.isNotBlank()) {
            "Request ID is required."
        }

        currentUserId()

        return client.postgrest.rpc(
            "send_paid_message",
            parameters = buildJsonObject {
                put("p_receiver_id", receiverId)
                put("p_content", cleanContent)
                put("p_request_id", requestId)
            }
        ).decodeAs<SendMessageResult>()
    }

    suspend fun uploadChatMedia(
        bytes: ByteArray,
        mediaType: String,
        mimeType: String,
        requestId: String
    ): String {
        val userId = currentUserId()

        require(bytes.isNotEmpty()) {
            "The selected file is empty."
        }
        require(bytes.size <= 50 * 1024 * 1024) {
            "The selected file exceeds the 50 MB limit."
        }
        require(requestId.isNotBlank()) {
            "Request ID is required."
        }

        val normalizedMime = mimeType.lowercase()

        val extension = when {
            mediaType == "photo" && normalizedMime == "image/jpeg" -> "jpg"
            mediaType == "photo" && normalizedMime == "image/png" -> "png"
            mediaType == "photo" && normalizedMime == "image/webp" -> "webp"
            mediaType == "video" && normalizedMime == "video/mp4" -> "mp4"
            mediaType == "video" && normalizedMime == "video/webm" -> "webm"
            else -> throw IllegalArgumentException(
                "This photo or video format is not supported."
            )
        }

        val path = "$userId/$requestId.$extension"

        client.storage
            .from(CHAT_MEDIA_BUCKET)
            .upload(
                path = path,
                data = bytes
            ) {
                // Reusing the same request ID reuses the same object path.
                // This permits recovery if an upload response was lost.
                upsert = true
                contentType = ContentType.parse(normalizedMime)
            }

        return path
    }

    suspend fun sendPaidMedia(
        receiverId: String,
        mediaType: String,
        objectPath: String,
        requestId: String
    ): SendMediaResult {
        require(receiverId.isNotBlank()) {
            "Recipient is required."
        }
        require(mediaType == "photo" || mediaType == "video") {
            "Invalid media type."
        }
        require(objectPath.isNotBlank()) {
            "Media file path is required."
        }
        require(requestId.isNotBlank()) {
            "Request ID is required."
        }

        currentUserId()

        return client.postgrest.rpc(
            "send_paid_media",
            parameters = buildJsonObject {
                put("p_receiver_id", receiverId)
                put("p_media_type", mediaType)
                put("p_object_path", objectPath)
                put("p_request_id", requestId)
            }
        ).decodeAs<SendMediaResult>()
    }

    suspend fun getConversation(
        otherUserId: String
    ): List<ChatMessage> {
        val myUserId = currentUserId()

        require(otherUserId.isNotBlank()) {
            "Conversation user is required."
        }
        require(otherUserId != myUserId) {
            "You cannot open a conversation with yourself."
        }

        val sentMessages = client.from("messages").select {
            filter {
                eq("sender_id", myUserId)
                eq("receiver_id", otherUserId)
            }
        }.decodeList<ChatMessage>()

        val receivedMessages = client.from("messages").select {
            filter {
                eq("sender_id", otherUserId)
                eq("receiver_id", myUserId)
            }
        }.decodeList<ChatMessage>()

        return (sentMessages + receivedMessages)
            .distinctBy { it.id }
            .sortedBy { it.createdAt }
    }

    suspend fun getConversationMedia(
        otherUserId: String
    ): List<ChatMediaRecord> {
        val myUserId = currentUserId()

        require(otherUserId.isNotBlank()) {
            "Conversation user is required."
        }

        val sentMedia = client.from("chat_media").select {
            filter {
                eq("sender_id", myUserId)
                eq("receiver_id", otherUserId)
            }
        }.decodeList<ChatMediaRecord>()

        val receivedMedia = client.from("chat_media").select {
            filter {
                eq("sender_id", otherUserId)
                eq("receiver_id", myUserId)
            }
        }.decodeList<ChatMediaRecord>()

        return (sentMedia + receivedMedia)
            .distinctBy { it.id }
            .sortedBy { it.createdAt }
    }

    suspend fun unlockMedia(
        mediaId: String
    ): UnlockMediaResult {
        require(mediaId.isNotBlank()) {
            "Media ID is required."
        }

        currentUserId()

        return client.postgrest.rpc(
            "unlock_chat_media",
            parameters = buildJsonObject {
                put("p_media_id", mediaId)
            }
        ).decodeAs<UnlockMediaResult>()
    }

    suspend fun createMediaUrl(
        objectPath: String
    ): String {
        require(objectPath.isNotBlank()) {
            "Media path is required."
        }

        currentUserId()

        return client.storage
            .from(CHAT_MEDIA_BUCKET)
            .createSignedUrl(
                path = objectPath,
                expiresIn = 3600.seconds
            )
    }
}
