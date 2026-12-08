
package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.result.decodeList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class MemberProfile(
    @SerialName("user_id")
    val userId: String,
    @SerialName("display_name")
    val displayName: String,
    val bio: String = "",
    val country: String,
    val gender: String,
    @SerialName("interested_in")
    val interestedIn: String,
    @SerialName("looking_for")
    val lookingFor: String = "Dating"
)

object ProfileRepository {

    suspend fun hasProfile(): Boolean {
        val user = SupabaseClient.client.auth.currentUserOrNull()
            ?: error("Please sign in before checking your profile.")

        val profiles = SupabaseClient.client
            .from("profiles")
            .select {
                filter {
                    eq("user_id", user.id)
                }
            }
            .decodeList<MemberProfile>()

        return profiles.isNotEmpty()
    }

    suspend fun saveProfile(
        username: String,
        bio: String,
        interestedIn: String
    ) {
        val user = SupabaseClient.client.auth.currentUserOrNull()
            ?: error("Please sign in before saving your profile.")

        val metadata = user.userMetadata

        val gender = metadata
            ?.get("gender")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: error("Registration gender could not be found.")

        val country = metadata
            ?.get("residence_country")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: error("Registration country could not be found.")

        val profile = MemberProfile(
            userId = user.id,
            displayName = username.trim(),
            bio = bio.trim(),
            country = country,
            gender = gender,
            interestedIn = interestedIn
        )

        SupabaseClient.client
            .from("profiles")
            .upsert(profile) {
                onConflict = "user_id"
            }
    }
}
