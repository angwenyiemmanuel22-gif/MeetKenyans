
package com.meetkenyans.app

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private val DiscoveryPink = Color(0xFFC2185B)
private val DiscoveryBackground = Color(0xFFFFF5FA)
private val DiscoveryInk = Color(0xFF352334)
private val DiscoveryMuted = Color(0xFF806D7A)

@Composable
fun DiscoveryScreen(
    onOpenProfile: () -> Unit,
    onVerify: () -> Unit,
    onOpenMessages: () -> Unit
) {
    var members by remember {
        mutableStateOf<List<DiscoveryMember>>(emptyList())
    }

    var likedMemberIds by remember {
        mutableStateOf<Set<String>>(emptySet())
    }

    var likingMemberIds by remember {
        mutableStateOf<Set<String>>(emptySet())
    }

    var receivedLikeCount by remember {
        mutableStateOf<Long?>(null)
    }

    var receivedLikes by remember {
        mutableStateOf<List<ReceivedMemberLike>>(emptyList())
    }

    var showPremiumPrompt by remember {
        mutableStateOf(false)
    }

    var showReceivedLikesDialog by remember {
        mutableStateOf(false)
    }

    var loadingReceivedLikes by remember {
        mutableStateOf(false)
    }

    var receivedLikesError by remember {
        mutableStateOf("")
    }

    var loading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var likeErrorMessage by remember {
        mutableStateOf("")
    }

    var selectedSafetyMember by remember { mutableStateOf<DiscoveryMember?>(null) }
    var showSafetyActions by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var selectedReportCategory by remember { mutableStateOf("Fake profile") }
    var reportDetails by remember { mutableStateOf("") }
    var safetyBusy by remember { mutableStateOf(false) }
    var safetyError by remember { mutableStateOf("") }

    val reportCategories = listOf(
        "Fake profile",
        "Scam or fraud",
        "Harassment or bullying",
        "Inappropriate content",
        "Underage user",
        "Threats or violence",
        "Other"
    )

    val scope = rememberCoroutineScope()

    suspend fun loadMembers() {
        loading = true
        errorMessage = ""
        likeErrorMessage = ""

        try {
            members = DiscoveryRepository.getDiscoverableMembers()

            likedMemberIds = try {
                LikesRepository.getMySentLikes()
                    .map { it.toUser }
                    .toSet()
            } catch (_: Exception) {
                emptySet()
            }

            receivedLikeCount = try {
                LikesRepository.getMyReceivedLikeCount()
            } catch (_: Exception) {
                null
            }
        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Unable to load members. Please try again."
        } finally {
            loading = false
        }
    }

    fun likeMember(memberUserId: String) {
        if (
            memberUserId in likedMemberIds ||
            memberUserId in likingMemberIds
        ) {
            return
        }

        scope.launch {
            likingMemberIds = likingMemberIds + memberUserId
            likeErrorMessage = ""

            try {
                LikesRepository.likeMember(memberUserId)
                likedMemberIds = likedMemberIds + memberUserId
            } catch (e: Exception) {
                likeErrorMessage = e.message
                    ?: "Unable to send like. Please try again."
            } finally {
                likingMemberIds = likingMemberIds - memberUserId
            }
        }
    }

    fun blockSelectedMember() {
        val member = selectedSafetyMember ?: return
        if (safetyBusy) return

        scope.launch {
            safetyBusy = true
            safetyError = ""

            try {
                SafetyRepository.blockMember(member.userId)

                members = members.filterNot {
                    it.userId == member.userId
                }

                likedMemberIds = likedMemberIds - member.userId
                likingMemberIds = likingMemberIds - member.userId

                showSafetyActions = false
                selectedSafetyMember = null
            } catch (e: Exception) {
                safetyError = e.message
                    ?: "Unable to block this member."
            } finally {
                safetyBusy = false
            }
        }
    }

    fun submitMemberReport() {
        val member = selectedSafetyMember ?: return
        if (safetyBusy) return

        scope.launch {
            safetyBusy = true
            safetyError = ""

            try {
                SafetyRepository.reportMember(
                    memberUserId = member.userId,
                    category = selectedReportCategory,
                    details = reportDetails
                )

                showReportDialog = false
                showSafetyActions = false
                selectedSafetyMember = null
                reportDetails = ""
            } catch (e: Exception) {
                safetyError = e.message
                    ?: "Unable to submit this report."
            } finally {
                safetyBusy = false
            }
        }
    }

    fun openReceivedLikes() {
        if (loadingReceivedLikes) return

        scope.launch {
            loadingReceivedLikes = true
            receivedLikesError = ""

            try {
                val result = LikesRepository.getMyReceivedLikes()
                receivedLikes = result
                showReceivedLikesDialog = true
            } catch (e: Exception) {
                val message = e.message ?: ""

                if (
                    message.contains(
                        "PREMIUM_REQUIRED",
                        ignoreCase = true
                    )
                ) {
                    showPremiumPrompt = true
                } else {
                    receivedLikesError =
                        "Unable to load your likes. Please try again."
                }
            } finally {
                loadingReceivedLikes = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadMembers()
    }

    if (showPremiumPrompt) {
        AlertDialog(
            onDismissRequest = {
                showPremiumPrompt = false
            },
            title = {
                Text(
                    "Unlock who likes you",
                    color = DiscoveryInk,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "Viewing the profiles of people who liked you is a Premium feature. Premium upgrades are not available yet.",
                    color = DiscoveryMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPremiumPrompt = false
                    }
                ) {
                    Text("Got it", color = DiscoveryPink)
                }
            },
            containerColor = Color.White
        )
    }

    if (showSafetyActions && selectedSafetyMember != null) {
        AlertDialog(
            onDismissRequest = {
                if (!safetyBusy) {
                    showSafetyActions = false
                    selectedSafetyMember = null
                    safetyError = ""
                }
            },
            title = {
                Text(
                    "Safety options",
                    color = DiscoveryInk,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        "What would you like to do with " +
                            selectedSafetyMember?.displayName + "?",
                        color = DiscoveryMuted
                    )

                    if (safetyError.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(safetyError, color = Color.Red)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSafetyActions = false
                        showReportDialog = true
                    },
                    enabled = !safetyBusy
                ) {
                    Text("Report", color = DiscoveryPink)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = { blockSelectedMember() },
                        enabled = !safetyBusy
                    ) {
                        Text(
                            if (safetyBusy) "Please wait..." else "Block",
                            color = Color.Red
                        )
                    }

                    TextButton(
                        onClick = {
                            showSafetyActions = false
                            selectedSafetyMember = null
                            safetyError = ""
                        },
                        enabled = !safetyBusy
                    ) {
                        Text("Cancel", color = DiscoveryMuted)
                    }
                }
            },
            containerColor = Color.White
        )
    }

    if (showReportDialog && selectedSafetyMember != null) {
        AlertDialog(
            onDismissRequest = {
                if (!safetyBusy) {
                    showReportDialog = false
                    selectedSafetyMember = null
                    safetyError = ""
                }
            },
            title = {
                Text(
                    "Report " + selectedSafetyMember?.displayName,
                    color = DiscoveryInk,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(modifier = Modifier.height(420.dp)) {
                    Text("Choose a reason:", color = DiscoveryMuted)

                    Spacer(Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(reportCategories) { category ->
                            TextButton(
                                onClick = {
                                    selectedReportCategory = category
                                },
                                enabled = !safetyBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = (
                                        if (selectedReportCategory == category) "✓ "
                                        else ""
                                    ) + category,
                                    color = if (
                                        selectedReportCategory == category
                                    ) {
                                        DiscoveryPink
                                    } else {
                                        DiscoveryInk
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = reportDetails,
                        onValueChange = {
                            if (it.length <= 1000) {
                                reportDetails = it
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text("Additional details (optional)")
                        },
                        maxLines = 3,
                        enabled = !safetyBusy
                    )

                    if (safetyError.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(safetyError, color = Color.Red)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { submitMemberReport() },
                    enabled = !safetyBusy
                ) {
                    Text(
                        if (safetyBusy) "Submitting..." else "Submit report",
                        color = DiscoveryPink
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (!safetyBusy) {
                            showReportDialog = false
                            selectedSafetyMember = null
                            safetyError = ""
                        }
                    },
                    enabled = !safetyBusy
                ) {
                    Text("Cancel", color = DiscoveryMuted)
                }
            },
            containerColor = Color.White
        )
    }

    if (showReceivedLikesDialog) {
        AlertDialog(
            onDismissRequest = {
                showReceivedLikesDialog = false
            },
            title = {
                Text(
                    "People who liked you",
                    color = DiscoveryInk,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (receivedLikes.isEmpty()) {
                    Text(
                        "Nobody has liked your profile yet. Check back later.",
                        color = DiscoveryMuted
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = receivedLikes,
                            key = { it.fromUser }
                        ) { person ->
                            ReceivedLikeCard(person)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showReceivedLikesDialog = false
                    }
                ) {
                    Text("Close", color = DiscoveryPink)
                }
            },
            containerColor = Color.White
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DiscoveryBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 20.dp,
                    end = 12.dp,
                    top = 14.dp,
                    bottom = 10.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Meet Kenyans",
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    color = DiscoveryInk
                )

                Text(
                    text = "Discover people to connect with",
                    fontSize = 12.sp,
                    color = DiscoveryMuted
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onOpenMessages) {
                    Text("Messages", color = DiscoveryPink)
                }

                TextButton(onClick = onOpenProfile) {
                    Text("My profile", color = DiscoveryPink)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    scope.launch {
                        loadMembers()
                    }
                },
                enabled = !loading
            ) {
                Text("Refresh profiles", color = DiscoveryPink)
            }

            TextButton(onClick = onVerify) {
                Text("Verify identity", color = DiscoveryPink)
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 14.dp,
                    vertical = 6.dp
                ),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(
                defaultElevation = 2.dp
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "People who liked you",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DiscoveryInk
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = receivedLikeCount?.let {
                            "$it people liked your profile"
                        } ?: "Your likes count is unavailable",
                        fontSize = 13.sp,
                        color = DiscoveryMuted
                    )

                    if (receivedLikesError.isNotBlank()) {
                        Spacer(Modifier.height(5.dp))

                        Text(
                            text = receivedLikesError,
                            fontSize = 11.sp,
                            color = Color.Red
                        )
                    }
                }

                TextButton(
                    onClick = {
                        openReceivedLikes()
                    },
                    enabled = !loadingReceivedLikes
                ) {
                    if (loadingReceivedLikes) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .width(17.dp)
                                .height(17.dp),
                            color = DiscoveryPink,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "View 🔒",
                            color = DiscoveryPink,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (likeErrorMessage.isNotBlank()) {
            Text(
                text = likeErrorMessage,
                color = Color.Red,
                fontSize = 12.sp,
                modifier = Modifier.padding(
                    horizontal = 18.dp,
                    vertical = 4.dp
                )
            )
        }

        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            color = DiscoveryPink
                        )

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = "Finding members for you...",
                            color = DiscoveryMuted
                        )
                    }
                }
            }

            errorMessage.isNotBlank() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Couldn't load profiles",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = DiscoveryInk
                        )

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = errorMessage,
                            color = DiscoveryMuted
                        )

                        Spacer(Modifier.height(18.dp))

                        Button(
                            onClick = {
                                scope.launch {
                                    loadMembers()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DiscoveryPink
                            )
                        ) {
                            Text("Try again")
                        }
                    }
                }
            }

            members.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No profiles to show yet",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = DiscoveryInk
                        )

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = "New members who match your preferences and have a main profile photo will appear here.",
                            color = DiscoveryMuted
                        )

                        Spacer(Modifier.height(18.dp))

                        Button(
                            onClick = {
                                scope.launch {
                                    loadMembers()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DiscoveryPink
                            )
                        ) {
                            Text("Refresh")
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(
                        items = members,
                        key = { it.userId }
                    ) { member ->
                        DiscoveryMemberCard(
                            member = member,
                            alreadyLiked = member.userId in likedMemberIds,
                            isLiking = member.userId in likingMemberIds,
                            onLike = {
                                likeMember(member.userId)
                            },
                            onSafety = {
                                selectedSafetyMember = member
                                safetyError = ""
                                showSafetyActions = true
                            }
                        )
                    }

                    item {
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceivedLikeCard(
    person: ReceivedMemberLike
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = DiscoveryBackground
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = person.displayName,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = DiscoveryInk
                )

                if (person.age != null) {
                    Spacer(Modifier.width(7.dp))

                    Text(
                        text = person.age.toString(),
                        color = DiscoveryMuted,
                        fontSize = 14.sp
                    )
                }
            }

            if (person.nationality.isNotBlank()) {
                Spacer(Modifier.height(4.dp))

                Text(
                    text = "Nationality: ${person.nationality}",
                    color = DiscoveryMuted,
                    fontSize = 12.sp
                )
            }

            if (person.country.isNotBlank()) {
                Spacer(Modifier.height(3.dp))

                Text(
                    text = "Lives in ${person.country}",
                    color = DiscoveryMuted,
                    fontSize = 12.sp
                )
            }

            if (person.lookingFor.isNotBlank()) {
                Spacer(Modifier.height(5.dp))

                Text(
                    text = "Looking for: ${person.lookingFor}",
                    color = DiscoveryPink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (person.bio.isNotBlank()) {
                Spacer(Modifier.height(7.dp))

                Text(
                    text = person.bio,
                    color = DiscoveryInk,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun DiscoveryMemberCard(
    member: DiscoveryMember,
    alreadyLiked: Boolean,
    isLiking: Boolean,
    onLike: () -> Unit,
    onSafety: () -> Unit
) {
    val mainPhoto = member.mainPhoto

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 3.dp
        )
    ) {
        Column {
            if (mainPhoto != null) {
                DiscoveryProfileImage(
                    imageUrl = mainPhoto.imageUrl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                )
            }

            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = member.displayName,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = DiscoveryInk
                    )

                    if (member.age != null) {
                        Spacer(Modifier.width(8.dp))

                        Text(
                            text = member.age.toString(),
                            fontSize = 18.sp,
                            color = DiscoveryMuted
                        )
                    }
                }

                if (member.nationality.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = "Nationality: ${member.nationality}",
                        color = DiscoveryMuted,
                        fontSize = 13.sp
                    )
                }

                if (member.country.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = "Lives in ${member.country}",
                        color = DiscoveryMuted,
                        fontSize = 13.sp
                    )
                }

                if (member.lookingFor.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Looking for: ${member.lookingFor}",
                        color = DiscoveryPink,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }

                if (member.bio.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = member.bio,
                        color = DiscoveryInk,
                        fontSize = 14.sp
                    )
                }

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = onLike,
                    enabled = !alreadyLiked && !isLiking,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DiscoveryPink,
                        disabledContainerColor = Color(0xFFF3D5E2),
                        disabledContentColor = DiscoveryPink
                    )
                ) {
                    when {
                        isLiking -> {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )

                            Spacer(Modifier.width(8.dp))

                            Text("Sending...")
                        }

                        alreadyLiked -> {
                            Text("Liked")
                        }

                        else -> {
                            Text("Like")
                        }
                    }
                }

                TextButton(
                    onClick = onSafety,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Report / Block", color = DiscoveryMuted)
                }
            }
        }
    }
}

@Composable
private fun DiscoveryProfileImage(
    imageUrl: String,
    modifier: Modifier = Modifier
) {
    val imageBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = imageUrl
    ) {
        value = withContext(Dispatchers.IO) {
            if (!imageUrl.startsWith("https://")) {
                null
            } else {
                var connection: HttpURLConnection? = null

                try {
                    connection = URL(imageUrl)
                        .openConnection() as HttpURLConnection

                    connection.connectTimeout = 15000
                    connection.readTimeout = 15000
                    connection.requestMethod = "GET"
                    connection.connect()

                    connection.inputStream.use { stream ->
                        BitmapFactory.decodeStream(stream)
                            ?.asImageBitmap()
                    }
                } catch (_: Exception) {
                    null
                } finally {
                    connection?.disconnect()
                }
            }
        }
    }

    Box(
        modifier = modifier.background(Color(0xFFFCE4EC)),
        contentAlignment = Alignment.Center
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap!!,
                contentDescription = "Member profile photo",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = "Loading photo...",
                color = DiscoveryMuted,
                fontSize = 14.sp
            )
        }
    }
}
