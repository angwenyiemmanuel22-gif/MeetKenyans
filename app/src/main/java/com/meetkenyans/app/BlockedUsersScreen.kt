package com.meetkenyans.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun BlockedUsersScreen(
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var members by remember {
        mutableStateOf<List<DiscoveryProfileRecord>>(emptyList())
    }

    var loading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var workingUserId by remember {
        mutableStateOf<String?>(null)
    }

    fun loadBlockedUsers() {
        scope.launch {
            loading = true
            errorMessage = ""

            try {
                val blockedIds =
                    SafetyRepository.getMyBlockedUserIds()

                val profiles = SupabaseClient.client
                    .from("profiles")
                    .select()
                    .decodeList<DiscoveryProfileRecord>()

                members = profiles.filter {
                    it.userId in blockedIds
                }
            } catch (e: Exception) {
                errorMessage =
                    e.message ?: "Could not load blocked users."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadBlockedUsers()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFFFF5FA))
            .padding(20.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("Back to profile")
        }

        Spacer(Modifier.height(12.dp))

        Text(
            "Manage blocked users",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF352334)
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "People you block cannot message you. You can unblock them here.",
            color = Color(0xFF806D7A)
        )

        Spacer(Modifier.height(20.dp))

        if (loading) {
            Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (errorMessage.isNotBlank()) {
            Text(
                errorMessage,
                color = Color(0xFFB3261E)
            )

            Spacer(Modifier.height(12.dp))

            Button(onClick = { loadBlockedUsers() }) {
                Text("Try again")
            }
        } else if (members.isEmpty()) {
            Text(
                "You haven't blocked anyone.",
                color = Color(0xFF806D7A)
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    members,
                    key = { it.userId }
                ) { member ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        )
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                Modifier.weight(1f)
                            ) {
                                Text(
                                    member.displayName,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF352334)
                                )

                                Text(
                                    member.country,
                                    color = Color(0xFF806D7A),
                                    fontSize = 13.sp
                                )
                            }

                            Button(
                                enabled = workingUserId == null,
                                onClick = {
                                    scope.launch {
                                        workingUserId = member.userId
                                        errorMessage = ""

                                        try {
                                            SafetyRepository.unblockMember(
                                                member.userId
                                            )

                                            members = members.filterNot {
                                                it.userId == member.userId
                                            }
                                        } catch (e: Exception) {
                                            errorMessage =
                                                e.message ?: "Could not unblock this user."
                                        } finally {
                                            workingUserId = null
                                        }
                                    }
                                }
                            ) {
                                Text(
                                    if (workingUserId == member.userId) {
                                        "Please wait..."
                                    } else {
                                        "Unblock"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (errorMessage.isNotBlank() && !loading) {
            Spacer(Modifier.height(12.dp))
            Text(
                errorMessage,
                color = Color(0xFFB3261E)
            )
        }
    }
}
