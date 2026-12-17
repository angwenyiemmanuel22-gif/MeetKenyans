package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DiscoveryProfileRecord(
    @SerialName("user_id")
    val userId: String,
    @SerialName("display_name")
    val displayName: String,
    val bio: String = "",
    val country: String = "",
    val gender: String = "",
    @SerialName("interested_in")
    val interestedIn: String = "",
    @SerialName("looking_for")
    val lookingFor: String = "Dating",
    val nationality: String = "",
    val age: Int? = null
)

data class DiscoveryPhoto(
    val photoId: String,
    val photoType: String,
    val imageUrl: String
)

data class DiscoveryMember(
    val userId: String,
    val displayName: String,
    val age: Int?,
    val bio: String,
    val country: String,
    val nationality: String,
    val gender: String,
    val lookingFor: String,
    val photos: List<DiscoveryPhoto>
) {
    val mainPhoto: DiscoveryPhoto?
        get() = photos.firstOrNull { it.photoType == "main" }

    val additionalPhotos: List<DiscoveryPhoto>
        get() = photos.filter { it.photoType == "additional" }
}

object DiscoveryRepository {

    private const val FIGURE_IT_OUT = "will figure it out later"

    private fun normaliseGender(value: String): String {
        return when (value.trim().lowercase()) {
            "male", "man", "men" -> "male"
            "female", "woman", "women" -> "female"
            else -> value.trim().lowercase()
        }
    }

    private fun preferenceMatches(
        preference: String,
        candidateGender: String
    ): Boolean {
        val cleanPreference = preference.trim().lowercase()

        if (
            cleanPreference.isBlank() ||
            cleanPreference == FIGURE_IT_OUT
        ) {
            return true
        }

        return normaliseGender(preference) ==
            normaliseGender(candidateGender)
    }

    private fun matchesPreferences(
        myGender: String,
        myPreference: String,
        candidateGender: String,
        candidatePreference: String
    ): Boolean {
        val matchesMyPreference = preferenceMatches(
            preference = myPreference,
            candidateGender = candidateGender
        )

        val matchesCandidatePreference = preferenceMatches(
            preference = candidatePreference,
            candidateGender = myGender
        )

        return matchesMyPreference && matchesCandidatePreference
    }

    suspend fun getDiscoverableMembers(): List<DiscoveryMember> {
        val currentUser = SupabaseClient.client.auth.currentUserOrNull()
            ?: error("Please sign in to discover members.")

        val myProfile = ProfileRepository.getCurrentProfile()
            ?: error("Complete your profile before discovering members.")

        val blockedUserIds = SafetyRepository.getMyBlockedUserIds()

        val profiles = SupabaseClient.client
            .from("profiles")
            .select()
            .decodeList<DiscoveryProfileRecord>()

        val eligibleProfiles = profiles.filter { candidate ->
            candidate.userId != currentUser.id &&
                candidate.userId !in blockedUserIds &&
                candidate.displayName.isNotBlank() &&
                candidate.gender.isNotBlank() &&
                matchesPreferences(
                    myGender = myProfile.gender,
                    myPreference = myProfile.interestedIn,
                    candidateGender = candidate.gender,
                    candidatePreference = candidate.interestedIn
                )
        }

        return eligibleProfiles.map { profile ->
            val photoRecords =
                ProfilePhotoRepository.getPhotos(profile.userId)

            val photos = photoRecords.mapNotNull { photo ->
                runCatching {
                    DiscoveryPhoto(
                        photoId = photo.id,
                        photoType = photo.photoType,
                        imageUrl = ProfilePhotoRepository.getPhotoUrl(
                            photo.photoPath
                        )
                    )
                }.getOrNull()
            }

            DiscoveryMember(
                userId = profile.userId,
                displayName = profile.displayName,
                age = profile.age,
                bio = profile.bio,
                country = profile.country,
                nationality = profile.nationality,
                gender = profile.gender,
                lookingFor = profile.lookingFor,
                photos = photos
            )
        }.filter { member ->
            member.mainPhoto != null
        }
    }
}
