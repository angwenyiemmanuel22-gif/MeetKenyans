
package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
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
        return SupabaseClient.client.storage
            .from(PROFILE_PHOTO_BUCKET)
            .createSignedUrl(
                path = photoPath,
                expiresIn = 3600.seconds
            )
    }

    private suspend fun uploadImage(
        imageBytes: ByteArray,
        userId: String
    ): String {
        require(imageBytes.isNotEmpty()) {
            "The selected image is empty."
        }

        require(imageBytes.size <= 10 * 1024 * 1024) {
            "This photo is too large. Please choose a smaller image."
        }

        val newPath = "$userId/${UUID.randomUUID()}.jpg"

        try {
            SupabaseClient.client.storage
                .from(PROFILE_PHOTO_BUCKET)
                .upload(
                    path = newPath,
                    data = imageBytes
                ) {
                    upsert = false
                    contentType = ContentType.Image.JPEG
                }
        } catch (e: Exception) {
            throw IllegalStateException(
                "We couldn't upload your photo to storage. Please check your connection and try again.",
                e
            )
        }

        return newPath
    }

    suspend fun uploadPhoto(
        imageBytes: ByteArray,
        photoType: String
    ) {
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

        val newPath = uploadImage(imageBytes, userId)
        val bucket = SupabaseClient.client.storage
            .from(PROFILE_PHOTO_BUCKET)

        try {
            if (photoType == "main" && existingMain != null) {
                SupabaseClient.client
                    .from("profile_photos")
                    .update({
                        set("photo_path", newPath)
                    }) {
                        filter {
                            eq("id", existingMain.id)
                            eq("user_id", userId)
                        }
                    }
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
            runCatching {
                bucket.delete(newPath)
            }
            throw IllegalStateException(
                "Your photo uploaded, but we couldn't save its profile record. Please try again.",
                e
            )
        }

        if (photoType == "main" && existingMain != null) {
            runCatching {
                bucket.delete(existingMain.photoPath)
            }
        }
    }

    suspend fun replacePhoto(
        photoId: String,
        imageBytes: ByteArray
    ) {
        val userId = currentUserId()

        val photo = getPhotos(userId).firstOrNull {
            it.id == photoId
        } ?: error("Photo not found.")

        val newPath = uploadImage(imageBytes, userId)
        val bucket = SupabaseClient.client.storage
            .from(PROFILE_PHOTO_BUCKET)

        try {
            SupabaseClient.client
                .from("profile_photos")
                .update({
                    set("photo_path", newPath)
                }) {
                    filter {
                        eq("id", photo.id)
                        eq("user_id", userId)
                    }
                }
        } catch (e: Exception) {
            runCatching {
                bucket.delete(newPath)
            }
            throw IllegalStateException(
                "Your photo uploaded, but we couldn't update its profile record. Please try again.",
                e
            )
        }

        runCatching {
            bucket.delete(photo.photoPath)
        }
    }

    suspend fun deletePhoto(photoId: String) {
        val userId = currentUserId()

        val photo = getPhotos(userId).firstOrNull {
            it.id == photoId
        } ?: error("Photo not found.")

        require(photo.photoType != "main") {
            "Your main profile photo is required and cannot be removed."
        }

        SupabaseClient.client
            .from("profile_photos")
            .delete {
                filter {
                    eq("id", photo.id)
                    eq("user_id", userId)
                }
            }

        SupabaseClient.client.storage
            .from(PROFILE_PHOTO_BUCKET)
            .delete(photo.photoPath)
    }
}
