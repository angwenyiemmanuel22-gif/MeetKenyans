
package com.meetkenyans.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import kotlinx.coroutines.launch

private val LikesPink = Color(0xFFC2185B)
private val LikesBackground = Color(0xFFFFF5FA)
private val LikesInk = Color(0xFF352334)
private val LikesMuted = Color(0xFF806D7A)
private val LikesError = Color(0xFFB3261E)

@Composable
fun LikesScreen() {
    val scope = rememberCoroutineScope()

    var receivedLikes by remember {
        mutableStateOf<List<ReceivedMemberLike>>(emptyList())
    }

    var likeCount by remember {
        mutableStateOf<Long?>(null)
    }

    var loading by remember {
        mutableStateOf(true)
    }

    var premiumRequired by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    suspend fun loadLikes() {
        loading = true
        errorMessage = ""
        premiumRequired = false

        try {
            likeCount = LikesRepository.getMyReceivedLikeCount()

            try {
                receivedLikes = LikesRepository.getMyReceivedLikes()
            } catch (e: Exception) {
                if (
                    e.message.orEmpty().contains(
                        "PREMIUM_REQUIRED",
                        ignoreCase = true
                    )
                ) {
                    premiumRequired = true
                    receivedLikes = emptyList()
                } else {
                    throw e
                }
            }
        } catch (e: Exception) {
            errorMessage = "Unable to load your likes. Please try again."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadLikes()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LikesBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Text(
                text = "Likes",
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                color = LikesInk
            )

            Spacer(Modifier.height(5.dp))

            Text(
                text = likeCount?.let {
                    "$it people liked your profile"
                } ?: "See who is interested in meeting you",
                fontSize = 13.sp,
                color = LikesMuted
            )
        }

        when {
            loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LikesPink)
                }
            }

            errorMessage.isNotBlank() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = errorMessage,
                        color = LikesError
                    )

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = {
                            scope.launch { loadLikes() }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LikesPink
                        )
                    ) {
                        Text("Try again")
                    }
                }
            }

            premiumRequired -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "♥",
                        fontSize = 54.sp,
                        color = LikesPink
                    )

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = "See who likes you",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = LikesInk
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "You can see how many people liked your profile. Upgrade to Premium to reveal their profiles.",
                        color = LikesMuted
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "Premium upgrades are not available yet.",
                        color = LikesMuted,
                        fontSize = 13.sp
                    )
                }
            }

            receivedLikes.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "♥",
                        fontSize = 48.sp,
                        color = LikesPink
                    )

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = "No likes yet",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = LikesInk
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "When someone likes your profile, they will appear here.",
                        color = LikesMuted
                    )

                    Spacer(Modifier.height(18.dp))

                    TextButton(
                        onClick = {
                            scope.launch { loadLikes() }
                        }
                    ) {
                        Text("Refresh", color = LikesPink)
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = 14.dp,
                        vertical = 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = receivedLikes,
                        key = { it.fromUser }
                    ) { person ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            ),
                            elevation = CardDefaults.cardElevation(
                                defaultElevation = 2.dp
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    text = buildString {
                                        append(person.displayName)
                                        person.age?.let {
                                            append(", $it")
                                        }
                                    },
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LikesInk
                                )

                                if (person.nationality.isNotBlank()) {
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        "Nationality: ${person.nationality}",
                                        color = LikesMuted,
                                        fontSize = 13.sp
                                    )
                                }

                                if (person.country.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Lives in ${person.country}",
                                        color = LikesMuted,
                                        fontSize = 13.sp
                                    )
                                }

                                if (person.lookingFor.isNotBlank()) {
                                    Spacer(Modifier.height(7.dp))
                                    Text(
                                        "Looking for: ${person.lookingFor}",
                                        color = LikesPink,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                if (person.bio.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        person.bio,
                                        color = LikesInk,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
