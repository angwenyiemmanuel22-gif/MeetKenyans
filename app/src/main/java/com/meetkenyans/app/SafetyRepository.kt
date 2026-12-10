
package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BlockRecord(
    @SerialName("blocker_id")
    val blockerId: String,

    @SerialName("blocked_id")
    val blockedId: String,

    @SerialName("created_at")
    val createdAt: String = ""
)

@Serializable
private data class NewBlockRecord(
    @SerialName("blocker_id")
    val blockerId: String,

    @SerialName("blocked_id")
    val blockedId: String
)

@Serializable
private data class NewReportRecord(
    @SerialName("reporter_id")
    val reporterId: String,

    @SerialName("reported_user_id")
    val reportedUserId: String,

    val category: String,
    val details: String? = null
)

object SafetyRepository {

    private suspend fun currentUserId(): String {
        return SupabaseClient.client.auth.currentUserOrNull()?.id
            ?: error("Please sign in first.")
    }

    suspend fun getMyBlockedUserIds(): Set<String> {
        val userId = currentUserId()

        return SupabaseClient.client
            .from("blocks")
            .select {
                filter {
                    eq("blocker_id", userId)
                }
            }
            .decodeList<BlockRecord>()
            .map { it.blockedId }
            .toSet()
    }

    suspend fun blockMember(memberUserId: String) {
        val userId = currentUserId()

        require(memberUserId.isNotBlank()) {
            "Invalid member."
        }

        require(memberUserId != userId) {
            "You cannot block your own account."
        }

        if (memberUserId in getMyBlockedUserIds()) {
            return
        }

        SupabaseClient.client
            .from("blocks")
            .insert(
                NewBlockRecord(
                    blockerId = userId,
                    blockedId = memberUserId
                )
            )
    }

    suspend fun unblockMember(memberUserId: String) {
        val userId = currentUserId()

        require(memberUserId.isNotBlank()) {
            "Invalid member."
        }

        SupabaseClient.client
            .from("blocks")
            .delete {
                filter {
                    eq("blocker_id", userId)
                    eq("blocked_id", memberUserId)
                }
            }
    }

    suspend fun reportMember(
        memberUserId: String,
        category: String,
        details: String = ""
    ) {
        val userId = currentUserId()

        val allowedCategories = setOf(
            "Fake profile",
            "Scam or fraud",
            "Harassment or bullying",
            "Inappropriate content",
            "Underage user",
            "Threats or violence",
            "Other"
        )

        require(memberUserId.isNotBlank()) {
            "Invalid member."
        }

        require(memberUserId != userId) {
            "You cannot report your own account."
        }

        require(category in allowedCategories) {
            "Select a valid report reason."
        }

        require(details.length <= 1000) {
            "Report details must be 1,000 characters or fewer."
        }

        SupabaseClient.client
            .from("reports")
            .insert(
                NewReportRecord(
                    reporterId = userId,
                    reportedUserId = memberUserId,
                    category = category,
                    details = details.trim().ifBlank { null }
                )
            )
    }
}
