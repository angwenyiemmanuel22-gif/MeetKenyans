
package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MemberLike(
    val id: String,

    @SerialName("from_user")
    val fromUser: String,

    @SerialName("to_user")
    val toUser: String,

    @SerialName("created_at")
    val createdAt: String
)

@Serializable
private data class NewMemberLike(
    @SerialName("from_user")
    val fromUser: String,

    @SerialName("to_user")
    val toUser: String
)

object LikesRepository {

    private suspend fun currentUserId(): String {
        return SupabaseClient.client.auth.currentUserOrNull()?.id
            ?: error("Please sign in first.")
    }

    suspend fun getMySentLikes(): List<MemberLike> {
        val userId = currentUserId()

        return SupabaseClient.client
            .from("likes")
            .select {
                filter {
                    eq("from_user", userId)
                }
            }
            .decodeList<MemberLike>()
    }

    suspend fun hasLikedMember(
        memberUserId: String
    ): Boolean {
        val userId = currentUserId()

        return getMySentLikes().any {
            it.toUser == memberUserId
        }
    }

    suspend fun likeMember(
        memberUserId: String
    ) {
        val userId = currentUserId()

        require(memberUserId.isNotBlank()) {
            "Invalid member."
        }

        require(memberUserId != userId) {
            "You cannot like your own profile."
        }

        if (hasLikedMember(memberUserId)) {
            return
        }

        SupabaseClient.client
            .from("likes")
            .insert(
                NewMemberLike(
                    fromUser = userId,
                    toUser = memberUserId
                )
            )
    }
}
