
package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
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
data class ReceivedMemberLike(
    @SerialName("from_user")
    val fromUser: String,

    @SerialName("created_at")
    val createdAt: String,

    @SerialName("display_name")
    val displayName: String,

    val age: Int? = null,
    val nationality: String = "",
    val country: String = "",

    @SerialName("looking_for")
    val lookingFor: String = "Dating",

    val bio: String = ""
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

    suspend fun getMyReceivedLikeCount(): Long {
        currentUserId()

        return SupabaseClient.client
            .postgrest
            .rpc("get_my_received_like_count")
            .decodeAs<Long>()
    }

    suspend fun getMyReceivedLikes(): List<ReceivedMemberLike> {
        currentUserId()

        return SupabaseClient.client
            .postgrest
            .rpc("get_my_received_likes")
            .decodeList<ReceivedMemberLike>()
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
