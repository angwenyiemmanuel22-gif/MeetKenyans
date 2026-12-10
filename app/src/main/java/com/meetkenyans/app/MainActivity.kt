
@Composable
fun MainAppScreen() {
    var page by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf("home") }
    var checkError by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableIntStateOf(0) }
    var chosenDocument by remember { mutableStateOf("National ID") }
    var selectedChatUserId by remember { mutableStateOf("") }
    var selectedChatDisplayName by remember { mutableStateOf("") }

    var profileSetupReturnPage by remember { mutableStateOf("home") }
    var returnAfterVerification by remember { mutableStateOf("home") }

    val scope = rememberCoroutineScope()

    fun openTab(tab: String) {
        selectedTab = tab
        page = tab
    }

    fun markIntroSeenAndNavigate(destination: String) {
        scope.launch {
            try {
                ProfileRepository.markVerificationIntroSeen()
                page = destination

                if (
                    destination == "home" ||
                    destination == "chats" ||
                    destination == "likes" ||
                    destination == "profile"
                ) {
                    selectedTab = destination
                }
            } catch (e: Exception) {
                checkError = e.message
                    ?: "Could not save your choice. Please try again."
            }
        }
    }

    LaunchedEffect(retryKey) {
        page = null
        checkError = null

        try {
            val savedProfile = ProfileRepository.getCurrentProfile()

            page = when {
                savedProfile == null ||
                    savedProfile.interestedIn.isBlank() ||
                    !savedProfile.onboardingCompleted -> {
                    profileSetupReturnPage = "home"
                    "profile_setup"
                }

                !savedProfile.verificationIntroSeen -> {
                    returnAfterVerification = "home"
                    "verification_intro"
                }

                else -> {
                    selectedTab = "home"
                    "home"
                }
            }
        } catch (e: Exception) {
            checkError = e.message
                ?: "Could not check your profile."
        }
    }

    if (checkError != null) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Soft)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "Unable to load your profile",
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                color = Ink
            )

            Spacer(Modifier.height(12.dp))
            Text(checkError!!, color = MutedText)
            Spacer(Modifier.height(20.dp))

            Button(onClick = { retryKey++ }) {
                Text("Try again")
            }
        }
        return
    }

    if (page == null) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Soft),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Gold)
                Spacer(Modifier.height(16.dp))
                Text("Checking your profile...", color = Ink)
            }
        }
        return
    }

    val showBottomBar =
        page == "home" ||
        page == "chats" ||
        page == "likes" ||
        page == "profile"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Soft)
    ) {
        Box(modifier = Modifier.weight(1f)) {
            when (page) {
                "verification_intro" -> OptionalVerificationIntro(
                    onSkip = {
                        markIntroSeenAndNavigate(returnAfterVerification)
                    },
                    onNext = {
                        markIntroSeenAndNavigate("document_choice")
                    }
                )

                "document_choice" -> IdentityDocumentChoiceScreen(
                    onBack = { page = "verification_intro" },
                    onContinue = {
                        chosenDocument = it
                        page = "document_confirmation"
                    }
                )

                "document_confirmation" -> IdentityDocumentConfirmationScreen(
                    selectedDocument = chosenDocument,
                    onBack = { page = "document_choice" },
                    onDone = {
                        page = returnAfterVerification
                        selectedTab = returnAfterVerification
                    }
                )

                "profile" -> ProfileScreen(
                    onVerify = {
                        returnAfterVerification = "profile"
                        page = "verification_intro"
                    },
                    onHome = { openTab("home") },
                    onEditProfile = {
                        profileSetupReturnPage = "profile"
                        page = "profile_setup"
                    },
                    onManageBlockedUsers = {
                        page = "blocked_users"
                    }
                )

                "blocked_users" -> BlockedUsersScreen(
                    onBack = { page = "profile" }
                )

                "profile_setup" -> ProfileSetupScreen(
                    onSaved = {
                        if (profileSetupReturnPage == "profile") {
                            page = "profile"
                            selectedTab = "profile"
                        } else {
                            returnAfterVerification = "home"
                            page = "verification_intro"
                        }
                    },
                    onBack = {
                        if (profileSetupReturnPage == "profile") {
                            page = "profile"
                            selectedTab = "profile"
                        }
                    }
                )

                "chats" -> MessagingScreen(
                    onBack = { openTab("home") },
                    onOpenConversation = { userId, displayName ->
                        selectedChatUserId = userId
                        selectedChatDisplayName = displayName
                        page = "conversation"
                    }
                )

                "likes" -> LikesScreen()

                "conversation" -> ConversationScreen(
                    otherUserId = selectedChatUserId,
                    otherDisplayName = selectedChatDisplayName,
                    onBack = {
                        page = "chats"
                        selectedTab = "chats"
                    }
                )

                else -> MainHomeScreen(
                    onOpenProfile = { openTab("profile") },
                    onVerify = {
                        returnAfterVerification = "home"
                        page = "verification_intro"
                    },
                    onOpenMessages = { openTab("chats") }
                )
            }
        }

        if (showBottomBar) {
            MeetKenyansBottomBar(
                selectedTab = selectedTab,
                onSelectTab = { openTab(it) }
            )
        }
    }
}

@Composable
private fun MeetKenyansBottomBar(
    selectedTab: String,
    onSelectTab: (String) -> Unit
) {
    val tabs = listOf(
        Triple("home", "⌂", "Home"),
        Triple("chats", "▤", "Chats"),
        Triple("likes", "♥", "Likes"),
        Triple("profile", "●", "Profile")
    )

    Surface(
        color = Color.White,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { (tab, symbol, label) ->
                val selected = selectedTab == tab

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            onSelectTab(tab)
                        }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = symbol,
                        color = if (selected) Purple else MutedText,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = label,
                        color = if (selected) Purple else MutedText,
                        fontSize = 11.sp,
                        fontWeight = if (selected) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Medium
                        }
                    )
                }
            }
        }
    }
}
