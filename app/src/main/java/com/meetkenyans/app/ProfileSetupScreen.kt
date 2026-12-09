
package com.meetkenyans.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private val ProfilePurple = Color(0xFF6728A5)
private val ProfileInk = Color(0xFF241B2F)
private val ProfileSoft = Color(0xFFFFF5FA)

@Composable
fun ProfileSetupScreen(
    onSaved: () -> Unit,
    onBack: () -> Unit
) {
    var gender by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var interestedIn by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }

    var hasExistingProfile by remember { mutableStateOf(false) }
    var loadingProfile by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()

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

                if (gender.isBlank() || country.isBlank()) {
                    errorMessage =
                        "Your registration details could not be loaded. Please contact support."
                }
            }
        } catch (e: Exception) {
            errorMessage =
                e.message ?: "Could not load your profile details."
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

            Spacer(modifier = Modifier.height(28.dp))

            if (loadingProfile) {
                CircularProgressIndicator(color = ProfilePurple)
                Spacer(modifier = Modifier.height(12.dp))
                Text("Loading your profile...")
            } else {
                Text(
                    text = "1. Your gender",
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
                    text = "2. Who would you like to meet?",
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

                Spacer(modifier = Modifier.height(10.dp))

                MeetOptionCard(
                    label = "Will figure it out later",
                    illustration = "🤔",
                    selected = interestedIn == "Will figure it out later",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        interestedIn = "Will figure it out later"
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "3. Your current country",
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
                    text = "4. Choose a username",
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
                    text = "5. Profile bio",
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
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 14.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                }

                Button(
                    onClick = {
                        when {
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
                                    } catch (e: Exception) {
                                        errorMessage =
                                            e.message ?: "Could not save your profile."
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
                    enabled = !saving && !loadingProfile,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ProfilePurple
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.height(22.dp)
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
        modifier = modifier.clickable { onClick() },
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
            color = if (selected) ProfilePurple else Color.LightGray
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
