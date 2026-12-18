
package com.meetkenyans.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private val ChatPink = Color(0xFFC2185B)
private val ChatBackground = Color(0xFFFFF5FA)
private val ChatInk = Color(0xFF352334)
private val ChatMuted = Color(0xFF806D7A)
private val ChatSuccess = Color(0xFF2E7D32)
private val ChatError = Color(0xFFB3261E)

@Serializable
private data class ChatMatchRecord(
    val id: String,
    @SerialName("user1_id") val user1Id: String,
    @SerialName("user2_id") val user2Id: String,
    @SerialName("created_at") val createdAt: String
)

@Serializable
private data class ChatProfileRecord(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String
)

@Serializable
private data class UnreadMessageRecord(
    val id: String,
    @SerialName("sender_id") val senderId: String
)

@Serializable
private data class MediaUnlockRecord(
    @SerialName("media_id") val mediaId: String
)

data class ChatListMember(
    val userId: String,
    val displayName: String,
    val matchedAt: String,
    val lastMessagePreview: String? = null,
    val lastMessageAt: String? = null,
    val unreadCount: Int = 0
)

private fun formatChatTimestamp(timestamp: String?): String {
    if (timestamp.isNullOrBlank()) return ""

    return runCatching {
        val rawTimestamp = timestamp.take(19)
        val parsed = SimpleDateFormat(
            "yyyy-MM-dd'T'HH:mm:ss",
            Locale.US
        ).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(rawTimestamp) ?: return@runCatching ""

        val now = Calendar.getInstance()
        val messageDate = Calendar.getInstance().apply { time = parsed }

        val sameDay =
            now.get(Calendar.YEAR) == messageDate.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == messageDate.get(Calendar.DAY_OF_YEAR)

        val pattern = if (sameDay) "h:mm a" else "MMM d"
        SimpleDateFormat(pattern, Locale.getDefault()).format(parsed)
    }.getOrDefault("")
}

object ChatListRepository {
    suspend fun getMyMatches(): List<ChatListMember> {
        val client = SupabaseClient.client
        val myUserId = client.auth.currentUserOrNull()?.id
            ?: error("Please sign in first.")

        val matches = client.from("matches")
            .select()
            .decodeList<ChatMatchRecord>()
            .filter { it.user1Id == myUserId || it.user2Id == myUserId }

        val visibleMatches = mutableListOf<ChatMatchRecord>()

        for (match in matches) {
            val otherUserId =
                if (match.user1Id == myUserId) match.user2Id else match.user1Id

            val isBlocked = client.postgrest.rpc(
                "is_blocked",
                parameters = buildJsonObject {
                    put("first_user", myUserId)
                    put("second_user", otherUserId)
                }
            ).decodeAs<Boolean>()

            if (!isBlocked) visibleMatches.add(match)
        }

        val sentMessages = client.from("messages").select {
            filter { eq("sender_id", myUserId) }
        }.decodeList<ChatMessage>()

        val receivedMessages = client.from("messages").select {
            filter { eq("receiver_id", myUserId) }
        }.decodeList<ChatMessage>()

        val unreadMessages = client.from("messages").select {
            filter {
                eq("receiver_id", myUserId)
                exact("read_at", null)
            }
        }.decodeList<UnreadMessageRecord>()

        val unreadCounts = unreadMessages.groupingBy { it.senderId }.eachCount()

        val latestMessageByUser = (sentMessages + receivedMessages)
            .groupBy {
                if (it.senderId == myUserId) it.receiverId else it.senderId
            }
            .mapValues { (_, userMessages) ->
                userMessages.maxByOrNull { it.createdAt }
            }

        return visibleMatches.mapNotNull { match ->
            val otherUserId =
                if (match.user1Id == myUserId) match.user2Id else match.user1Id

            runCatching {
                val profile = client.from("profiles").select {
                    filter { eq("user_id", otherUserId) }
                }.decodeList<ChatProfileRecord>().firstOrNull()

                profile?.let {
                    val latestMessage = latestMessageByUser[otherUserId]
                    val preview = latestMessage?.content?.let { content ->
                        val prefix =
                            if (latestMessage.senderId == myUserId) "You: " else ""
                        val fullPreview = prefix + content.replace("\n", " ").trim()
                        if (fullPreview.length > 64) {
                            fullPreview.take(61) + "..."
                        } else {
                            fullPreview
                        }
                    }

                    ChatListMember(
                        userId = it.userId,
                        displayName = it.displayName,
                        matchedAt = match.createdAt,
                        lastMessagePreview = preview,
                        lastMessageAt = latestMessage?.createdAt,
                        unreadCount = unreadCounts[otherUserId] ?: 0
                    )
                }
            }.getOrNull()
        }.sortedByDescending { it.lastMessageAt ?: it.matchedAt }
    }
}

@Composable
fun MessagingScreen(
    onBack: () -> Unit,
    onOpenConversation: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var members by remember { mutableStateOf<List<ChatListMember>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    suspend fun loadChats(showLoading: Boolean = true) {
        if (showLoading) {
            loading = true
            error = ""
        }

        try {
            members = ChatListRepository.getMyMatches()
            if (showLoading) error = ""
        } catch (e: Exception) {
            if (showLoading) {
                error = "Unable to load your chats. Please try again."
            }
        } finally {
            if (showLoading) loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadChats()
        while (true) {
            delay(15000)
            loadChats(showLoading = false)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(ChatBackground)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Messages",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = ChatInk
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = { scope.launch { loadChats() } },
                enabled = !loading
            ) {
                Text("Refresh", color = ChatPink)
            }
        }

        when {
            loading -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = ChatPink)
            }

            error.isNotBlank() -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(error, color = ChatError)
                Spacer(Modifier.height(14.dp))
                Button(onClick = { scope.launch { loadChats() } }) {
                    Text("Try again")
                }
            }

            members.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("♥", fontSize = 48.sp, color = ChatPink)
                Spacer(Modifier.height(12.dp))
                Text(
                    "No conversations yet",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = ChatInk
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "When someone likes you back and you match, you can start chatting here.",
                    color = ChatMuted
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(members, key = { it.userId }) { member ->
                    Card(
                        onClick = {
                            onOpenConversation(member.userId, member.displayName)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp).background(
                                    Color(0xFFFCE4EC),
                                    CircleShape
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    member.displayName.take(1).uppercase(),
                                    color = ChatPink,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(Modifier.width(14.dp))

                            Column(Modifier.weight(1f)) {
                                Text(
                                    member.displayName,
                                    color = ChatInk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    member.lastMessagePreview ?: "You matched. Say hello!",
                                    color = ChatMuted,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    formatChatTimestamp(member.lastMessageAt ?: member.matchedAt),
                                    color = ChatMuted,
                                    fontSize = 11.sp
                                )

                                if (member.unreadCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                                            .background(ChatPink, CircleShape)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            if (member.unreadCount > 99) "99+"
                                            else member.unreadCount.toString(),
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                } else {
                                    Text("›", color = ChatPink, fontSize = 24.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConversationScreen(
    otherUserId: String,
    otherDisplayName: String,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val repository = remember { MessagingRepository() }

    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var mediaRecords by remember { mutableStateOf<List<ChatMediaRecord>>(emptyList()) }
    var unlockedMediaIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var draft by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var balanceMessage by remember { mutableStateOf("") }
    var myUserId by remember { mutableStateOf("") }

    var pendingRequestId by rememberSaveable(otherUserId) {
        mutableStateOf<String?>(null)
    }
    var pendingRequestContent by rememberSaveable(otherUserId) {
        mutableStateOf<String?>(null)
    }

    // Save media retry details through ordinary activity/process recreation.
    var pendingMediaRequestId by rememberSaveable(otherUserId) {
        mutableStateOf<String?>(null)
    }
    var pendingMediaType by rememberSaveable(otherUserId) {
        mutableStateOf<String?>(null)
    }
    var pendingMediaUri by rememberSaveable(otherUserId) {
        mutableStateOf<String?>(null)
    }
    var pendingMediaObjectPath by rememberSaveable(otherUserId) {
        mutableStateOf<String?>(null)
    }

    suspend fun markConversationRead() {
        SupabaseClient.client.postgrest.rpc(
            "mark_conversation_read",
            parameters = buildJsonObject {
                put("p_other_user_id", otherUserId)
            }
        )
    }

    suspend fun loadMessages(showLoading: Boolean = true) {
        if (showLoading) {
            loading = true
            error = ""
        }

        try {
            myUserId = SupabaseClient.client.auth.currentUserOrNull()?.id
                ?: error("Please sign in first.")

            markConversationRead()
            messages = repository.getConversation(otherUserId)
            mediaRecords = repository.getConversationMedia(otherUserId)

            val unlockRows = SupabaseClient.client.from("media_unlocks").select {
                filter { eq("user_id", myUserId) }
            }.decodeList<MediaUnlockRecord>()

            unlockedMediaIds = unlockRows.map { it.mediaId }.toSet()
            error = ""
        } catch (e: Exception) {
            if (showLoading) {
                error = "Unable to load messages. Please try again."
            }
        } finally {
            if (showLoading) loading = false
        }
    }

    LaunchedEffect(otherUserId) {
        loadMessages()
        val client = SupabaseClient.client
        val channel = client.channel("conversation-$otherUserId")
        val messageChanges = channel.postgresChangeFlow<PostgresAction>(
            schema = "public"
        ) {
            table = "messages"
        }

        val realtimeJob = launch {
            messageChanges.collect {
                loadMessages(showLoading = false)
            }
        }

        try {
            channel.subscribe(blockUntilSubscribed = true)
            while (true) {
                delay(5000)
                loadMessages(showLoading = false)
            }
        } finally {
            realtimeJob.cancel()
            runCatching { client.realtime.removeChannel(channel) }
        }
    }

    fun clearPendingMedia() {
        pendingMediaRequestId = null
        pendingMediaType = null
        pendingMediaUri = null
        pendingMediaObjectPath = null
    }

    fun sendCurrentMessage() {
        if (sending || draft.isBlank()) return

        val messageText = draft.trim()
        if (pendingRequestContent != messageText || pendingRequestId == null) {
            pendingRequestId = UUID.randomUUID().toString()
            pendingRequestContent = messageText
        }

        val requestId = pendingRequestId!!

        scope.launch {
            sending = true
            error = ""
            balanceMessage = ""

            try {
                val result = repository.sendMessage(
                    otherUserId,
                    messageText,
                    requestId
                )

                if (result.status.equals("success", ignoreCase = true)) {
                    draft = ""
                    pendingRequestId = null
                    pendingRequestContent = null
                    balanceMessage = result.remainingCoins?.let {
                        "Message sent. Remaining coins: $it"
                    } ?: "Message sent. 3 coins charged."
                    loadMessages(showLoading = false)
                } else {
                    error = when (result.status.lowercase()) {
                        "insufficient_coins" ->
                            "You need 3 coins to send this message."
                        "contact_details_not_allowed",
                        "contact_sharing_blocked" ->
                            "Sharing phone numbers or WhatsApp contact details is not allowed."
                        "not_matched" ->
                            "You can only message someone you have matched with."
                        "blocked" ->
                            "Messaging is unavailable for this conversation."
                        else ->
                            "Message could not be sent. Please try again."
                    }
                }
            } catch (e: Exception) {
                error = "Message could not be sent. Please try again."
            } finally {
                sending = false
            }
        }
    }

    // This function always reuses the saved request ID.
    // If the upload path has already been saved, it skips uploading entirely.
    fun processPendingMedia(uriOverride: Uri? = null) {
        if (sending) return

        val requestId = pendingMediaRequestId ?: return
        val mediaType = pendingMediaType ?: return
        val savedPath = pendingMediaObjectPath

        scope.launch {
            sending = true
            error = ""
            balanceMessage = ""

            try {
                var objectPath = savedPath

                if (objectPath.isNullOrBlank()) {
                    val selectedUri = uriOverride
                        ?: pendingMediaUri?.let { Uri.parse(it) }
                        ?: throw IllegalStateException(
                            "Please select the same file again to continue this upload."
                        )

                    val mimeType = context.contentResolver.getType(selectedUri)
                        ?: throw IllegalArgumentException(
                            "Could not identify this file format."
                        )

                    val bytes = context.contentResolver.openInputStream(selectedUri)?.use {
                        it.readBytes()
                    } ?: throw IllegalStateException(
                        "Could not read the selected file. Please select it again."
                    )

                    if (bytes.size > 50 * 1024 * 1024) {
                        throw IllegalArgumentException(
                            "The selected file exceeds the 50 MB limit."
                        )
                    }

                    objectPath = repository.uploadChatMedia(
                        bytes = bytes,
                        mediaType = mediaType,
                        mimeType = mimeType,
                        requestId = requestId
                    )

                    // Save the successful upload path before calling the paid RPC.
                    // If the RPC response is lost, Retry will not upload again.
                    pendingMediaObjectPath = objectPath
                }

                val result = repository.sendPaidMedia(
                    receiverId = otherUserId,
                    mediaType = mediaType,
                    objectPath = objectPath,
                    requestId = requestId
                )

                if (result.status.equals("success", ignoreCase = true)) {
                    balanceMessage = result.remainingCoins?.let {
                        "${mediaType.replaceFirstChar { c -> c.uppercase() }} sent. Remaining coins: $it"
                    } ?: if (mediaType == "photo") {
                        "Photo sent. 9 coins charged."
                    } else {
                        "Video sent. 17 coins charged."
                    }

                    clearPendingMedia()
                    loadMessages(showLoading = false)
                } else {
                    error = when (result.status.lowercase()) {
                        "insufficient_coins" -> {
                            val message = if (mediaType == "photo") {
                                "You need 9 coins to send a photo."
                            } else {
                                "You need 17 coins to send a video."
                            }
                            // This is a definite rejection, not an ambiguous timeout.
                            clearPendingMedia()
                            message
                        }

                        "not_matched" -> {
                            clearPendingMedia()
                            "You can only send media to someone you have matched with."
                        }

                        "blocked" -> {
                            clearPendingMedia()
                            "Media messaging is unavailable for this conversation."
                        }

                        "upload_not_found" ->
                            "The upload could not be verified. Please retry."

                        else ->
                            "Media could not be sent. Please retry."
                    }
                }
            } catch (e: Exception) {
                // Keep request ID and object path. The server may have completed
                // the request even if the response did not reach this device.
                error = e.message
                    ?: "Media could not be sent. Your request has been kept for retry."
            } finally {
                sending = false
            }
        }
    }

    fun uploadSelectedMedia(uri: Uri?, mediaType: String) {
        if (uri == null || sending) return

        // Do not replace an unresolved request with a new request.
        if (pendingMediaRequestId != null) {
            if (pendingMediaType != mediaType) {
                error = "Please finish or retry your pending media request first."
                return
            }

            // Keep the same request ID, but use the newly selected file URI.
            pendingMediaUri = uri.toString()
            pendingMediaObjectPath = null
            processPendingMedia(uri)
            return
        }

        pendingMediaRequestId = UUID.randomUUID().toString()
        pendingMediaType = mediaType
        pendingMediaUri = uri.toString()
        pendingMediaObjectPath = null

        processPendingMedia(uri)
    }

    fun retryPendingMedia() {
        if (sending) return

        val savedPath = pendingMediaObjectPath
        if (!savedPath.isNullOrBlank()) {
            // The file is already uploaded. Retry only the paid RPC.
            processPendingMedia()
            return
        }

        val savedUri = pendingMediaUri
        if (savedUri != null) {
            // Try the saved URI first. If Android no longer grants access,
            // the user can choose the file again below.
            processPendingMedia(Uri.parse(savedUri))
        } else {
            error = "Please select the same file again to continue your pending request."
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uploadSelectedMedia(uri, "photo")
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uploadSelectedMedia(uri, "video")
    }

    val mediaByMessageId = remember(mediaRecords) {
        mediaRecords.mapNotNull { media ->
            media.messageId?.let { it to media }
        }.toMap()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChatBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("Back", color = ChatPink)
            }

            Column {
                Text(
                    otherDisplayName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = ChatInk
                )
                Text(
                    "Matched conversation",
                    fontSize = 12.sp,
                    color = ChatMuted
                )
            }
        }

        if (loading) {
            Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = ChatPink)
            }
        } else if (error.isNotBlank() && messages.isEmpty()) {
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(error, color = ChatError)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    val mine = message.senderId == myUserId
                    val media = mediaByMessageId[message.id]

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (mine) {
                            Arrangement.End
                        } else {
                            Arrangement.Start
                        }
                    ) {
                        if (media != null) {
                            val unlocked = mine || media.id in unlockedMediaIds

                            Card(
                                modifier = Modifier.widthIn(max = 280.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (mine) {
                                        Color(0xFFF8D5E4)
                                    } else {
                                        Color.White
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        if (media.mediaType == "photo") {
                                            "📷 Photo"
                                        } else {
                                            "🎥 Video"
                                        },
                                        color = ChatInk,
                                        fontWeight = FontWeight.Bold
                                    )

                                    if (unlocked) {
                                        Text(
                                            "Tap below to view this ${media.mediaType}.",
                                            color = ChatMuted,
                                            fontSize = 12.sp
                                        )
                                        Button(
                                            onClick = {
                                                unlockAndOpenMedia(
                                                    media = media,
                                                    myUserId = myUserId,
                                                    unlockedMediaIds = unlockedMediaIds,
                                                    onUnlocked = { unlockedMediaIds = it },
                                                    onBalance = { balanceMessage = it },
                                                    onError = { error = it },
                                                    onSending = { sending = it },
                                                    repository = repository,
                                                    context = context,
                                                    scope = scope
                                                )
                                            },
                                            enabled = !sending,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = ChatPink
                                            )
                                        ) {
                                            Text("Open ${media.mediaType}")
                                        }
                                    } else {
                                        Text(
                                            if (media.mediaType == "photo") {
                                                "Unlock this photo for 9 coins."
                                            } else {
                                                "Unlock this video for 12 coins."
                                            },
                                            color = ChatMuted,
                                            fontSize = 12.sp
                                        )
                                        Button(
                                            onClick = {
                                                unlockAndOpenMedia(
                                                    media = media,
                                                    myUserId = myUserId,
                                                    unlockedMediaIds = unlockedMediaIds,
                                                    onUnlocked = { unlockedMediaIds = it },
                                                    onBalance = { balanceMessage = it },
                                                    onError = { error = it },
                                                    onSending = { sending = it },
                                                    repository = repository,
                                                    context = context,
                                                    scope = scope
                                                )
                                            },
                                            enabled = !sending,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = ChatPink
                                            )
                                        ) {
                                            Text(
                                                if (media.mediaType == "photo") {
                                                    "Unlock photo · 9 coins"
                                                } else {
                                                    "Unlock video · 12 coins"
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (mine) ChatPink else Color.White,
                                modifier = Modifier.widthIn(max = 300.dp)
                            ) {
                                Text(
                                    message.content,
                                    modifier = Modifier.padding(
                                        horizontal = 14.dp,
                                        vertical = 10.dp
                                    ),
                                    color = if (mine) Color.White else ChatInk
                                )
                            }
                        }
                    }
                }
            }
        }

        if (pendingMediaRequestId != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF0D9))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Media send not confirmed",
                        color = ChatInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Your original request is saved. Retry it before starting another media send.",
                        color = ChatMuted,
                        fontSize = 12.sp
                    )

                    if (error.isNotBlank()) {
                        Text(error, color = ChatError, fontSize = 12.sp)
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { retryPendingMedia() },
                            enabled = !sending,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChatPink
                            )
                        ) {
                            Text("Retry")
                        }

                        if (pendingMediaObjectPath.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    if (pendingMediaType == "photo") {
                                        photoPicker.launch("image/*")
                                    } else {
                                        videoPicker.launch("video/*")
                                    }
                                },
                                enabled = !sending
                            ) {
                                Text("Choose file again", color = ChatPink)
                            }
                        }
                    }
                }
            }
        }

        if (balanceMessage.isNotBlank()) {
            Text(
                balanceMessage,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                color = ChatSuccess,
                fontSize = 12.sp
            )
        }

        if (error.isNotBlank() && messages.isNotEmpty() && pendingMediaRequestId == null) {
            Text(
                error,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                color = ChatError,
                fontSize = 12.sp
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { photoPicker.launch("image/*") },
                    enabled = !sending && pendingMediaRequestId == null,
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Text("Photo", color = ChatPink)
                }

                OutlinedButton(
                    onClick = { videoPicker.launch("video/*") },
                    enabled = !sending && pendingMediaRequestId == null,
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Text("Video", color = ChatPink)
                }

                BasicTextField(
                    value = draft,
                    onValueChange = {
                        if (it.length <= 3000) draft = it
                    },
                    modifier = Modifier
                        .weight(1f)
                        .background(ChatBackground, RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    enabled = !sending,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = ChatInk,
                        fontSize = 14.sp
                    ),
                    decorationBox = { innerTextField ->
                        Box {
                            if (draft.isEmpty()) {
                                Text(
                                    "Write a message...",
                                    color = ChatMuted,
                                    fontSize = 14.sp
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                Button(
                    onClick = { sendCurrentMessage() },
                    enabled = !sending && draft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChatPink
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    if (sending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Send")
                    }
                }
            }

            Spacer(Modifier.height(5.dp))

            Text(
                "Text: 3 coins · Photo: 9 coins + 9 to unlock · Video: 17 coins + 12 to unlock",
                modifier = Modifier.fillMaxWidth(),
                color = ChatMuted,
                fontSize = 10.sp
            )
        }
    }
}

private fun unlockAndOpenMedia(
    media: ChatMediaRecord,
    myUserId: String,
    unlockedMediaIds: Set<String>,
    onUnlocked: (Set<String>) -> Unit,
    onBalance: (String) -> Unit,
    onError: (String) -> Unit,
    onSending: (Boolean) -> Unit,
    repository: MessagingRepository,
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope
) {
    if (false) return

    scope.launch {
        onSending(true)
        onError("")
        onBalance("")

        try {
            val mine = media.senderId == myUserId

            if (!mine && media.id !in unlockedMediaIds) {
                val result = repository.unlockMedia(media.id)

                if (
                    result.status != "success" &&
                    result.status != "already_unlocked"
                ) {
                    onError(
                        when (result.status.lowercase()) {
                            "insufficient_coins" ->
                                if (media.mediaType == "photo") {
                                    "You need 9 coins to unlock this photo."
                                } else {
                                    "You need 12 coins to unlock this video."
                                }
                            "not_authorized" ->
                                "Only the recipient can unlock this media."
                            "not_matched" ->
                                "You are no longer matched with this person."
                            "blocked" ->
                                "This media is unavailable."
                            else ->
                                "Media could not be unlocked. Please try again."
                        }
                    )
                    return@launch
                }

                onUnlocked(unlockedMediaIds + media.id)
                onBalance(
                    result.remainingCoins?.let {
                        "Media unlocked. Remaining coins: $it"
                    } ?: "Media unlocked."
                )
            }

            val signedUrl = repository.createMediaUrl(media.objectPath)
            val mimeType = if (media.mediaType == "photo") {
                "image/*"
            } else {
                "video/*"
            }

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(signedUrl), mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
        } catch (e: Exception) {
            onError(e.message ?: "Unable to open this media.")
        } finally {
            onSending(false)
        }
    }
}
