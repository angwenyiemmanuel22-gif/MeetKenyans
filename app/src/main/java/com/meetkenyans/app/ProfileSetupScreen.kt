package com.meetkenyans.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

private val ProfilePurple = Color(0xFF6728A5)
private val ProfileInk = Color(0xFF241B2F)
private val ProfileSoft = Color(0xFFFFF5FA)
private val ProfileSuccess = Color(0xFF2E7D32)
private val ProfileError = Color(0xFFB3261E)

private suspend fun bitmapToJpeg(bitmap: Bitmap): ByteArray =
    withContext(Dispatchers.IO) {
        val maxDimension = 1280
        val scale = minOf(
            1f,
            maxDimension.toFloat() / maxOf(bitmap.width, bitmap.height)
        )

        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else bitmap

        val output = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, 85, output)

        if (resized !== bitmap) resized.recycle()

        output.toByteArray()
    }

private suspend fun readImageBytes(
    context: android.content.Context,
    uri: Uri
): ByteArray = withContext(Dispatchers.IO) {
    val bitmap = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it)
    } ?: error("Could not open the selected image.")

    try {
        val maxDimension = 1280
        val scale = minOf(
            1f,
            maxDimension.toFloat() / maxOf(bitmap.width, bitmap.height)
        )

        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else bitmap

        val output = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, 85, output)

        if (resized !== bitmap) resized.recycle()

        output.toByteArray()
    } finally {
        bitmap.recycle()
    }
}

private suspend fun downloadProfileImage(imageUrl: String): Bitmap? =
    withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null

        try {
            connection = URL(imageUrl).openConnection() as HttpURLConnection
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.connect()

            connection.inputStream.use {
                BitmapFactory.decodeStream(it)
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

@Composable
fun ProfileSetupScreen(
    onSaved: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var gender by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var interestedIn by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }

    var hasExistingProfile by remember { mutableStateOf(false) }
    var loadingProfile by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var uploadingPhoto by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf("") }
    var photoMessage by remember { mutableStateOf("") }

    var photos by remember {
        mutableStateOf<List<ProfilePhoto>>(emptyList())
    }

    val photoBitmaps = remember {
        mutableStateMapOf<String, Bitmap>()
    }

    var showPhotoOptions by remember { mutableStateOf(false) }
    var targetPhotoType by remember { mutableStateOf("main") }
    var targetPhotoId by remember { mutableStateOf<String?>(null) }

    suspend fun refreshPhotos() {
        val loadedPhotos = ProfilePhotoRepository.getMyPhotos()
        photos = loadedPhotos
        photoBitmaps.clear()

        loadedPhotos.forEach { photo ->
            try {
                val signedUrl =
                    ProfilePhotoRepository.getPhotoUrl(photo.photoPath)

                val bitmap = downloadProfileImage(signedUrl)

                if (bitmap != null) {
                    photoBitmaps[photo.id] = bitmap
                }
            } catch (_: Exception) {
                // Keep the saved photo record if image loading fails.
            }
        }
    }

    suspend fun saveSelectedPhoto(bytes: ByteArray) {
        if (targetPhotoType == "main") {
            ProfilePhotoRepository.uploadPhoto(
                imageBytes = bytes,
                photoType = "main"
            )
        } else if (targetPhotoId != null) {
            ProfilePhotoRepository.replacePhoto(
                photoId = targetPhotoId!!,
                imageBytes = bytes
            )
        } else {
            ProfilePhotoRepository.uploadPhoto(
                imageBytes = bytes,
                photoType = "additional"
            )
        }

        refreshPhotos()
        photoMessage = "Photo saved successfully."
    }

    suspend fun uploadSelectedImage(bitmap: Bitmap) {
        uploadingPhoto = true
        photoMessage = ""
        errorMessage = ""

        try {
            val bytes = bitmapToJpeg(bitmap)
            saveSelectedPhoto(bytes)
        } catch (e: Exception) {
            errorMessage = e.message
                ?: "We couldn't save your photo. Please try again."
        } finally {
            uploadingPhoto = false
            targetPhotoId = null
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                uploadingPhoto = true
                photoMessage = ""
                errorMessage = ""

                try {
                    val bytes = readImageBytes(context, uri)
                    saveSelectedPhoto(bytes)
                } catch (e: Exception) {
                    errorMessage = e.message
                        ?: "We couldn't save your photo. Please try again."
                } finally {
                    uploadingPhoto = false
                    targetPhotoId = null
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            scope.launch {
                try {
                    uploadSelectedImage(bitmap)
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            val user = SupabaseClient.client.auth.currentUserOrNull()

            if (user == null) {
                errorMessage = "Please sign in again to continue."
            } else {
                val metadata = user.userMetadata

                gender = metadata
                    ?.get("gender")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: ""

                country = metadata
                    ?.get("residence_country")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: ""

                val savedProfile = ProfileRepository.getCurrentProfile()

                if (savedProfile != null) {
                    hasExistingProfile = true
                    username = savedProfile.displayName
                    bio = savedProfile.bio
                    interestedIn = savedProfile.interestedIn

                    if (gender.isBlank()) {
                        gender = savedProfile.gender
                    }

                    if (country.isBlank()) {
                        country = savedProfile.country
                    }
                }

                refreshPhotos()

                if (gender.isBlank() || country.isBlank()) {
                    errorMessage =
                        "Some registration details are missing. Please contact support."
                }
            }
        } catch (_: Exception) {
            errorMessage =
                "We couldn't load your profile details. Please try again."
        } finally {
            loadingProfile = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ProfileSoft
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = if (hasExistingProfile) {
                    "Edit your profile"
                } else {
                                        "Create your profile"
                },
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = ProfileInk
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Tell other members a little about yourself.",
                color = Color.Gray,
                fontSize = 15.sp
            )

            Spacer(modifier = Modifier.height(24.dp))

            if (loadingProfile) {
                CircularProgressIndicator(color = ProfilePurple)
                Spacer(modifier = Modifier.height(12.dp))
                Text("Loading your profile...")
            } else {
                Text(
                    text = "1. Main profile photo",
                    fontWeight = FontWeight.Bold,
                    color = ProfileInk,
                    fontSize = 17.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                val mainPhoto = photos.firstOrNull {
                    it.photoType == "main"
                }

                if (mainPhoto != null) {
                    val mainBitmap = photoBitmaps[mainPhoto.id]

                    if (mainBitmap != null) {
                        Image(
                            bitmap = mainBitmap.asImageBitmap(),
                            contentDescription = "Main profile photo",
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.15f),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp),
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            BoxPhotoPlaceholder(
                                "Photo saved. Image could not be loaded."
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        BoxPhotoPlaceholder(
                            "A main profile photo is required."
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        targetPhotoType = "main"
                        targetPhotoId = null
                        errorMessage = ""
                        showPhotoOptions = true
                    },
                    enabled = !uploadingPhoto,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (mainPhoto == null) {
                            "Add main photo"
                        } else {
                            "Change main photo"
                        }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "2. Additional photos (optional)",
                    fontWeight = FontWeight.Bold,
                    color = ProfileInk,
                    fontSize = 17.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "You can add up to five more photos. These are optional.",
                    color = Color.Gray,
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                val additionalPhotos = photos.filter {
                    it.photoType == "additional"
                }

                additionalPhotos.forEach { photo ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp)
                        ) {
                            val bitmap = photoBitmaps[photo.id]

                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Additional profile photo",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                BoxPhotoPlaceholder(
                                    "Photo saved. Image could not be loaded."
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        targetPhotoType = "additional"
                                        targetPhotoId = photo.id
                                        errorMessage = ""
                                        showPhotoOptions = true
                                    },
                                    enabled = !uploadingPhoto,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Replace")
                                }

                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            try {
                                                ProfilePhotoRepository.deletePhoto(
                                                    photo.id
                                                )
                                                refreshPhotos()
                                                photoMessage =
                                                    "Photo removed successfully."
                                                errorMessage = ""
                                            } catch (_: Exception) {
                                                errorMessage =
                                                    "We couldn't remove this photo. Please try again."
                                            }
                                        }
                                    },
                                    enabled = !uploadingPhoto
                                ) {
                                    Text(
                                        "Remove",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                if (additionalPhotos.size < 5) {
                    OutlinedButton(
                        onClick = {
                            targetPhotoType = "additional"
                            targetPhotoId = null
                            errorMessage = ""
                            showPhotoOptions = true
                        },
                        enabled = !uploadingPhoto,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Add another photo (${additionalPhotos.size}/5)"
                        )
                    }
                } else {
                    Text(
                        text = "You have reached the five additional photo limit.",
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                }

                if (uploadingPhoto) {
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = ProfilePurple
                        )

                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Uploading photo...")
                    }
                }

                if (photoMessage.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = photoMessage,
                        color = ProfileSuccess,
                        fontSize = 14.sp
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "3. Your gender",
                    fontWeight = FontWeight.Bold,
                    color = ProfileInk,
                    fontSize = 17.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = gender,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Gender") },
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "4. Who would you like to meet?",
                    fontWeight = FontWeight.Bold,
                    color = ProfileInk,
                    fontSize = 17.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MeetOptionCard(
                        label = "Male",
                        illustration = "👨",
                        selected = interestedIn == "Male",
                        modifier = Modifier.weight(1f),
                        onClick = { interestedIn = "Male" }
                    )

                    MeetOptionCard(
                        label = "Female",
                        illustration = "👩",
                        selected = interestedIn == "Female",
                        modifier = Modifier.weight(1f),
                        onClick = { interestedIn = "Female" }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "5. Your current country",
                    fontWeight = FontWeight.Bold,
                    color = ProfileInk,
                    fontSize = 17.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = country,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Country of residence") },
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "6. Choose a username",
                    fontWeight = FontWeight.Bold,
                    color = ProfileInk,
                    fontSize = 17.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        errorMessage = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Username") },
                    placeholder = {
                        Text("What should people call you?")
                    },
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "7. Profile bio",
                    fontWeight = FontWeight.Bold,
                    color = ProfileInk,
                    fontSize = 17.sp
                )
                                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("About yourself") },
                    placeholder = {
                        Text("Write something interesting about yourself...")
                    },
                    minLines = 4,
                    maxLines = 6
                )

                Spacer(modifier = Modifier.height(20.dp))

                if (errorMessage.isNotBlank()) {
                    Text(
                        text = errorMessage,
                        color = ProfileError,
                        fontSize = 14.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                }

                Button(
                    onClick = {
                        when {
                            photos.none {
                                it.photoType == "main"
                            } -> {
                                errorMessage =
                                    "Please add your main profile photo before continuing."
                            }

                            gender.isBlank() || country.isBlank() -> {
                                errorMessage =
                                    "Your registration details are missing."
                            }

                            interestedIn.isBlank() -> {
                                errorMessage =
                                    "Please choose who you would like to meet."
                            }

                            username.trim().length < 3 -> {
                                errorMessage =
                                    "Your username must have at least 3 characters."
                            }

                            else -> {
                                saving = true
                                errorMessage = ""

                                scope.launch {
                                    try {
                                        ProfileRepository.saveProfile(
                                            username = username,
                                            bio = bio,
                                            interestedIn = interestedIn
                                        )

                                        onSaved()
                                    } catch (_: Exception) {
                                        errorMessage =
                                            "We couldn't save your profile. Please try again."
                                    } finally {
                                        saving = false
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    enabled = !saving &&
                        !loadingProfile &&
                        !uploadingPhoto,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ProfilePurple
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(22.dp)
                        )

                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Saving...")
                    } else {
                        Text(
                            text = if (hasExistingProfile) {
                                "Update profile"
                            } else {
                                "Save profile"
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.LightGray,
                        contentColor = ProfileInk
                    )
                ) {
                    Text("Back")
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showPhotoOptions) {
        AlertDialog(
            onDismissRequest = {
                showPhotoOptions = false
            },
            title = {
                Text(
                    text = "Add your photo",
                    color = ProfileInk,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Choose how you want to add your photo.",
                        color = Color.Gray,
                        fontSize = 14.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PhotoSourceCard(
                            emoji = "📷",
                            title = "Camera",
                            subtitle = "Take a new photo",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showPhotoOptions = false
                                cameraLauncher.launch(null)
                            }
                        )

                        PhotoSourceCard(
                            emoji = "🖼️",
                            title = "Gallery",
                            subtitle = "Choose a photo",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showPhotoOptions = false
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            }
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = {
                        showPhotoOptions = false
                    }
                ) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(22.dp),
            containerColor = ProfileSoft
        )
    }
}

@Composable
private fun PhotoSourceCard(
    emoji: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(140.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        border = BorderStroke(
            width = 1.dp,
            color = Color(0xFFE4D4EF)
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = emoji,
                fontSize = 34.sp
            )

            Spacer(modifier = Modifier.height(7.dp))

            Text(
                text = title,
                color = ProfilePurple,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = subtitle,
                color = Color.Gray,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun BoxPhotoPlaceholder(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFFF3EAF7),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "📷",
                fontSize = 30.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = message,
                color = ProfileInk,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun MeetOptionCard(
    label: String,
    illustration: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable {
            onClick()
        },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                Color(0xFFF0E3FF)
            } else {
                Color.White
            }
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                ProfilePurple
            } else {
                Color.LightGray
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontWeight = FontWeight.Bold,
                color = ProfileInk,
                fontSize = 15.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = illustration,
                fontSize = 42.sp
            )

            if (selected) {
                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Selected",
                    color = ProfilePurple,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}
