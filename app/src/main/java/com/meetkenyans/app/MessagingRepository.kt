
package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class ChatMessage(
    val id: String,
    @SerialName("sender_id")
    val senderId: String,
    @SerialName("receiver_id")
    val receiverId: String,
    val content: String,
    @SerialName("created_at")
    val createdAt: String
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

class MessagingRepository {

    private val client = SupabaseClient.client

    private fun currentUserId(): String {
        return client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("You must be logged in.")
    }

    /**
     * Sends a message through the secure Supabase RPC.
     * The backend checks safety, match status and wallet balance,
     * then charges 3 coins only when the message is accepted.
     */
    suspend fun sendMessage(
        receiverId: String,
        content: String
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

        currentUserId()

        return client.postgrest.rpc(
            function = "send_paid_message",
            parameters = buildJsonObject {
                put("p_receiver_id", receiverId)
                put("p_content", cleanContent)
            }
        ).decodeAs<SendMessageResult>()
    }

    /**
     * Loads messages exchanged between the signed-in user
     * and another user. Supabase RLS controls access.
     */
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

        val sentMessages = client
            .from("messages")
            .select {
                filter {
                    eq("sender_id", myUserId)
                    eq("receiver_id", otherUserId)
                }
            }
            .decodeList<ChatMessage>()

        val receivedMessages = client
            .from("messages")
            .select {
                filter {
                    eq("sender_id", otherUserId)
                    eq("receiver_id", myUserId)
                }
            }
            .decodeList<ChatMessage>()

        return (sentMessages + receivedMessages)
            .sortedBy { it.createdAt }
    }
}
