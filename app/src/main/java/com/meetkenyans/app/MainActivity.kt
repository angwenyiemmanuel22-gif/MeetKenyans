
@Composable
fun MainAppScreen() {
    var page by remember { mutableStateOf<String?>(null) }
    var checkError by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableIntStateOf(0) }
    var chosenDocument by remember { mutableStateOf("National ID") }
    var selectedChatUserId by remember { mutableStateOf("") }
    var selectedChatDisplayName by remember { mutableStateOf("") }

    // Determines where profile editing and verification should return.
    var profileSetupReturnPage by remember { mutableStateOf("home") }
    var returnAfterVerification by remember { mutableStateOf("home") }

    val scope = rememberCoroutineScope()

    fun markIntroSeenAndNavigate(destination: String) {
        scope.launch {
            try {
                ProfileRepository.markVerificationIntroSeen()
                page = destination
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

                else -> "home"
            }
        } catch (e: Exception) {
            checkError = e.message ?: "Could not check your profile."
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

            Text(checkError ?: "Please check your connection.", color = MutedText)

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
            onDone = { page = returnAfterVerification }
        )

        "profile" -> ProfileScreen(
            onVerify = {
                returnAfterVerification = "profile"
                page = "verification_intro"
            },
            onHome = { page = "home" },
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
                } else {
                    returnAfterVerification = "home"
                    page = "verification_intro"
                }
            },
            onBack = {
                page = profileSetupReturnPage
            }
        )

        "messages" -> MessagingScreen(
            onBack = { page = "home" },
            onOpenConversation = { userId, displayName ->
                selectedChatUserId = userId
                selectedChatDisplayName = displayName
                page = "conversation"
            }
        )

        "conversation" -> ConversationScreen(
            otherUserId = selectedChatUserId,
            otherDisplayName = selectedChatDisplayName,
            onBack = { page = "messages" }
        )

        else -> MainHomeScreen(
            onOpenProfile = { page = "profile" },
            onVerify = {
                returnAfterVerification = "home"
                page = "verification_intro"
            },
            onOpenMessages = { page = "messages" }
        )
    }
}
