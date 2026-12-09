package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.from
import io.ktor.http.ContentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.seconds
import java.util.UUID

private const val PROFILE_PHOTO_BUCKET = "profile-photos"

@Serializable
data class ProfilePhoto(
    val id: String,
    @SerialName("user_id")
    val userId: String,
    @SerialName("photo_path")
    val photoPath: String,
    @SerialName("photo_type")
    val photoType: String,
    @SerialName("display_order")
    val displayOrder: Int
)

@Serializable
private data class NewProfilePhoto(
    @SerialName("user_id")
    val userId: String,
    @SerialName("photo_path")
    val photoPath: String,
    @SerialName("photo_type")
    val photoType: String,
    @SerialName("display_order")
    val displayOrder: Int
)

@Serializable
private data class PhotoPathUpdate(
    @SerialName("photo_path")
    val photoPath: String
)

object ProfilePhotoRepository {

    private suspend fun currentUserId(): String {
        return SupabaseClient.client.auth.currentUserOrNull()?.id
            ?: error("Please sign in first.")
    }

    suspend fun getPhotos(userId: String): List<ProfilePhoto> {
        return SupabaseClient.client
            .from("profile_photos")
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeList<ProfilePhoto>()
            .sortedWith(
                compareBy<ProfilePhoto> {
                    if (it.photoType == "main") 0 else 1
                }.thenBy { it.displayOrder }
            )
    }

    suspend fun getMyPhotos(): List<ProfilePhoto> {
        return getPhotos(currentUserId())
    }

    suspend fun getPhotoUrl(photoPath: String): String {
        return SupabaseClient.client
            .storage
            .from(PROFILE_PHOTO_BUCKET)
            .createSignedUrl(
                path = photoPath,
                expiresIn = 3600.seconds
            )
    }

    suspend fun uploadPhoto(
        imageBytes: ByteArray,
        photoType: String
    ) {
        require(imageBytes.isNotEmpty()) {
            "The selected image is empty."
        }

        require(photoType == "main" || photoType == "additional") {
            "Invalid photo type."
        }

        val userId = currentUserId()
        val existingPhotos = getPhotos(userId)

        val existingMain = existingPhotos.firstOrNull {
            it.photoType == "main"
        }

        val additionalPhotos = existingPhotos.filter {
            it.photoType == "additional"
        }

        if (photoType == "additional" && additionalPhotos.size >= 5) {
            error("You can add a maximum of five additional photos.")
        }

        val nextOrder = if (photoType == "main") {
            0
        } else {
            (additionalPhotos.maxOfOrNull { it.displayOrder } ?: 0) + 1
        }

        val newPath = "$userId/${UUID.randomUUID()}.jpg"

        val bucket = SupabaseClient.client
            .storage
            .from(PROFILE_PHOTO_BUCKET)

        bucket.upload(newPath, imageBytes) {
            contentType = ContentType.Image.JPEG
            upsert = false
        }

        try {
            if (photoType == "main" && existingMain != null) {
                SupabaseClient.client
                    .from("profile_photos")
                    .update(PhotoPathUpdate(newPath)) {
                        filter {
                            eq("id", existingMain.id)
                            eq("user_id", userId)
                        }
                    }

                bucket.delete(existingMain.photoPath)
            } else {
                SupabaseClient.client
                    .from("profile_photos")
                    .insert(
                        NewProfilePhoto(
                            userId = userId,
                            photoPath = newPath,
                            photoType = photoType,
                            displayOrder = nextOrder
                        )
                    )
            }
        } catch (e: Exception) {
            try {
                bucket.delete(newPath)
            } catch (_: Exception) {
            }
            throw e
        }
    }

    suspend fun deletePhoto(photoId: String) {
        val userId = currentUserId()

        val photo = getPhotos(userId).firstOrNull {
            it.id == photoId
        } ?: error("Photo not found.")

        SupabaseClient.client
            .from("profile_photos")
            .delete {
                filter {
                    eq("id", photo.id)
                    eq("user_id", userId)
                }
            }

        SupabaseClient.client
            .storage
            .from(PROFILE_PHOTO_BUCKET)
            .delete(photo.photoPath)
    }
}
