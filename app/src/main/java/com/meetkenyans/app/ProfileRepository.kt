
package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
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
    val lookingFor: String = "Dating",
    @SerialName("onboarding_completed")
    val onboardingCompleted: Boolean = false,
    @SerialName("verification_intro_seen")
    val verificationIntroSeen: Boolean = false
)

object ProfileRepository {

    suspend fun getCurrentProfile(): MemberProfile? {
        val user = SupabaseClient.client.auth.currentUserOrNull()
            ?: error("Please sign in before loading your profile.")

        return SupabaseClient.client
            .from("profiles")
            .select {
                filter {
                    eq("user_id", user.id)
                }
            }
            .decodeList<MemberProfile>()
            .firstOrNull()
    }

    suspend fun hasProfile(): Boolean {
        return getCurrentProfile() != null
    }

    suspend fun saveProfile(
        username: String,
        bio: String,
        interestedIn: String
    ) {
        val user = SupabaseClient.client.auth.currentUserOrNull()
            ?: error("Please sign in before saving your profile.")

        val existingProfile = getCurrentProfile()
        val metadata = user.userMetadata

        val gender = metadata
            ?.get("gender")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: existingProfile?.gender
            ?: error("Registration gender could not be found.")

        val country = metadata
            ?.get("residence_country")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: existingProfile?.country
            ?: error("Registration country could not be found.")

        val profile = MemberProfile(
            userId = user.id,
            displayName = username.trim(),
            bio = bio.trim(),
            country = country,
            gender = gender,
            interestedIn = interestedIn,
            lookingFor = existingProfile?.lookingFor ?: "Dating",
            onboardingCompleted = true,
            verificationIntroSeen =
                existingProfile?.verificationIntroSeen ?: false
        )

        SupabaseClient.client
            .from("profiles")
            .upsert(profile) {
                onConflict = "user_id"
            }
    }

    suspend fun markVerificationIntroSeen() {
        val user = SupabaseClient.client.auth.currentUserOrNull()
            ?: error("Please sign in before updating onboarding status.")

        SupabaseClient.client
            .from("profiles")
            .update({
                set("verification_intro_seen", true)
            }) {
                filter {
                    eq("user_id", user.id)
                }
            }
    }
}
