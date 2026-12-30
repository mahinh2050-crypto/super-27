package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.localization.LocalAppStrings
import com.example.core.model.CallMode
import com.example.core.model.CallParticipant
import com.example.core.model.CallRole
import com.example.core.model.CommunityConfig
import com.example.core.model.CommunityMessage
import com.example.core.model.MessageType
import com.example.core.model.UiState
import com.example.core.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingCenter
import com.example.ui.components.MemberAvatar
import com.example.ui.components.PillTag
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.Super27Card
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepBlue
import com.example.ui.theme.SoftPink
import com.example.ui.theme.SoftPinkDark
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun CommunityChatScreen(
    profile: UserProfile,
    community: CommunityConfig?,
    messagesState: UiState<List<CommunityMessage>>,
    isSending: Boolean = false,
    sendError: String? = null,
    canPinMessages: Boolean = profile.adminAccess,
    onDismissSendError: () -> Unit = {},
    onRetryMessages: () -> Unit = {},
    onSendMessage: (
        text: String,
        type: MessageType,
        mediaLabel: String,
        replyTo: CommunityMessage?,
        pin: Boolean,
        onResult: (Result<Unit>) -> Unit,
    ) -> Unit,
    onReact: (CommunityMessage, String) -> Unit,
    onReport: (CommunityMessage) -> Unit,
    onTogglePin: (CommunityMessage) -> Unit,
    onAdminDelete: (CommunityMessage) -> Unit,
    onOpenCall: () -> Unit,
    onOpenMembers: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var draft by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<CommunityMessage?>(null) }
    var pinAsAnnouncement by remember { mutableStateOf(false) }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val pinnedMessage = remember(messages) { messages.lastOrNull { it.pinned && !it.deletedByAdmin } }

    val submitCurrentDraft = {
        val clean = draft.trim()
        if (clean.isNotEmpty() && !isSending) {
            val usePin = pinAsAnnouncement && canPinMessages
            onSendMessage(
                clean,
                if (usePin) MessageType.ANNOUNCEMENT else MessageType.TEXT,
                "",
                replyTarget,
                usePin,
            ) { result ->
                if (result.isSuccess) {
                    draft = ""
                    replyTarget = null
                    pinAsAnnouncement = false
                }
            }
        }
    }

    // Zero-permission Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSendMessage(
                draft.ifBlank { "Shared image" },
                MessageType.IMAGE,
                uri.lastPathSegment ?: "image.jpg",
                replyTarget,
                false,
            ) { result ->
                if (result.isSuccess) {
                    draft = ""
                    replyTarget = null
                    onShowNotice(strings.storageAttachNotice)
                }
            }
        }
    }

    // Zero-permission Storage Access Framework document picker
    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var fileName = "document.pdf"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    fileName = cursor.getString(idx) ?: fileName
                }
            }
            onSendMessage(
                draft.ifBlank { "Shared file: $fileName" },
                MessageType.DOCUMENT,
                fileName,
                replyTarget,
                false,
            ) { result ->
                if (result.isSuccess) {
                    draft = ""
                    replyTarget = null
                    onShowNotice(strings.storageAttachNotice)
                }
            }
        }
    }

    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(messages.size, imeBottom > 0) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Header — strictly ONE group (community/main)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = community?.name?.ifBlank { strings.communityChatTitle } ?: strings.communityChatTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = strings.oneGroupSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onOpenCall, modifier = Modifier.testTag("chat_call_button")) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneInTalk,
                        contentDescription = strings.groupAudioCall,
                        tint = if (community?.parsedCallMode != CallMode.NONE && community?.parsedCallMode != null) SuccessGreen else MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = onOpenMembers, modifier = Modifier.testTag("chat_members_button")) {
                    Icon(Icons.Rounded.Group, contentDescription = strings.members, tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        // Pinned Announcement Strip
        if (pinnedMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = pinnedMessage.text,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Messages List
        when (messagesState) {
            UiState.Loading -> LoadingCenter(modifier = Modifier.weight(1f).fillMaxWidth())
            is UiState.Error -> ErrorStateView(
                message = messagesState.message,
                onRetry = onRetryMessages,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            is UiState.Success -> {
                if (messages.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.Campaign,
                        title = strings.noMessagesYet,
                        subtitle = strings.oneGroupSubtitle,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            ChatBubbleItem(
                                message = msg,
                                isMine = msg.senderUid == profile.userId,
                                isAdmin = profile.adminAccess,
                                onReply = { replyTarget = msg },
                                onReact = { emoji -> onReact(msg, emoji) },
                                onReport = { onReport(msg) },
                                onTogglePin = { onTogglePin(msg) },
                                onAdminDelete = { onAdminDelete(msg) },
                            )
                        }
                    }
                }
            }
        }

        // Reply Preview Bar
        AnimatedVisibility(visible = replyTarget != null) {
            replyTarget?.let { target ->
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Reply, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${strings.replyingTo} ${target.senderName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(target.text, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { replyTarget = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.cancel)
                        }
                    }
                }
            }
        }

        // Send Error Banner (keeps draft intact)
        AnimatedVisibility(visible = !sendError.isNullOrBlank()) {
            sendError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().testTag("chat_send_error_banner"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismissSendError) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.close,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }
        }

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                if (canPinMessages) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = pinAsAnnouncement,
                            onClick = { pinAsAnnouncement = !pinAsAnnouncement },
                            label = { Text(strings.pinMessage, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, null, Modifier.size(15.dp)) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isSending,
                        modifier = Modifier.testTag("chat_attach_image"),
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = "Attach image", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = {
                            docPicker.launch(arrayOf("application/pdf", "image/*"))
                        },
                        enabled = !isSending,
                        modifier = Modifier.testTag("chat_attach_doc"),
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = "Attach PDF", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = {
                            draft = it
                            if (!sendError.isNullOrBlank()) onDismissSendError()
                        },
                        placeholder = { Text(strings.typeMessage) },
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitCurrentDraft() }),
                        modifier = Modifier.weight(1f).testTag("chat_message_input"),
                    )
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = { submitCurrentDraft() },
                        enabled = !isSending && draft.isNotBlank(),
                        modifier = Modifier.testTag("chat_send_button"),
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = strings.send,
                                tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(
    message: CommunityMessage,
    isMine: Boolean,
    isAdmin: Boolean,
    onReply: () -> Unit,
    onReact: (String) -> Unit,
    onReport: () -> Unit,
    onTogglePin: () -> Unit,
    onAdminDelete: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var menuExpanded by remember { mutableStateOf(false) }
    val quickEmojis = listOf("👍", "❤️", "🔥", "🎉")

    val bubbleColor = when {
        message.deletedByAdmin -> MaterialTheme.colorScheme.surfaceVariant
        message.parsedType == MessageType.ANNOUNCEMENT -> SoftPink.copy(alpha = 0.35f)
        isMine -> DeepBlue
        else -> MaterialTheme.colorScheme.surface
    }
    val textColor = if (isMine && !message.deletedByAdmin && message.parsedType != MessageType.ANNOUNCEMENT) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!isMine) {
            MemberAvatar(message.senderName, message.senderAvatarUrl, size = 34.dp)
            Spacer(Modifier.width(8.dp))
        }
        Box {
            Surface(
                onClick = { if (!message.deletedByAdmin) menuExpanded = true },
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isMine) 18.dp else 4.dp,
                    bottomEnd = if (isMine) 4.dp else 18.dp,
                ),
                color = bubbleColor,
                tonalElevation = 1.dp,
                modifier = Modifier.widthIn(max = 290.dp),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (isMine) "You" else message.senderName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isMine && textColor == Color.White) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary,
                        )
                        if (message.pinned) {
                            Icon(Icons.Rounded.PushPin, null, tint = if (textColor == Color.White) Color.White else SoftPinkDark, modifier = Modifier.size(12.dp))
                        }
                        if (message.reportedBy.isNotEmpty() && isAdmin) {
                            PillTag("⚠ ${message.reportedBy.size}", SoftPink, DangerRed)
                        }
                    }

                    if (message.replyToSnippet.isNotBlank() && !message.deletedByAdmin) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = textColor.copy(alpha = 0.1f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = message.replyToSnippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = textColor.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(3.dp))
                    if (message.deletedByAdmin) {
                        Text(
                            text = strings.messageDeleted,
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        if (message.mediaLabel.isNotBlank()) {
                            PillTag(
                                text = "${message.parsedType.name}: ${message.mediaLabel}",
                                bg = textColor.copy(alpha = 0.14f),
                                fg = textColor,
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(text = message.text, style = MaterialTheme.typography.bodyMedium, color = textColor)
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatTimestamp(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.65f),
                    )

                    if (message.reactions.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            message.reactions.entries.take(5).forEach { (emoji, count) ->
                                Surface(
                                    onClick = { onReact(emoji) },
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                ) {
                                    Text(
                                        text = "$emoji $count",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            quickEmojis.forEach { emoji ->
                                Text(emoji, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    },
                    onClick = { menuExpanded = false; onReact(quickEmojis.first()) },
                )
                DropdownMenuItem(
                    text = { Text(strings.reply) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Reply, null) },
                    onClick = { menuExpanded = false; onReply() },
                )
                DropdownMenuItem(
                    text = { Text(strings.reportMessage) },
                    leadingIcon = { Icon(Icons.Rounded.Flag, null) },
                    onClick = { menuExpanded = false; onReport() },
                )
                if (isAdmin) {
                    DropdownMenuItem(
                        text = { Text(if (message.pinned) strings.unpinMessage else strings.pinMessage) },
                        leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                        onClick = { menuExpanded = false; onTogglePin() },
                    )
                    DropdownMenuItem(
                        text = { Text(strings.delete, color = DangerRed) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = DangerRed) },
                        onClick = { menuExpanded = false; onAdminDelete() },
                    )
                }
            }
        }
    }
}

@Composable
fun GroupCallScreen(
    profile: UserProfile,
    community: CommunityConfig?,
    participants: List<CallParticipant>,
    onStartCallMode: (CallMode) -> Unit,
    onJoinCall: (cameraOn: Boolean, startMuted: Boolean) -> Unit,
    onUpdateControls: (muted: Boolean, cameraOn: Boolean, handRaised: Boolean) -> Unit,
    onPromoteSpeaker: (uid: String, promote: Boolean) -> Unit,
    onAllowAllSpeakers: () -> Unit = {},
    onLeaveCall: () -> Unit,
    onShowNotice: (String) -> Unit = {},
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val myEntry = participants.firstOrNull { it.uid == profile.userId }
    val activeMode = community?.parsedCallMode ?: CallMode.NONE
    val canSelfUnmute = activeMode != CallMode.STAGE || myEntry?.parsedRole != CallRole.LISTENER || profile.adminAccess
    val hasListeners = participants.any { it.parsedRole == CallRole.LISTENER }

    var micPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var camPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingMicAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingCamAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micPermissionGranted = granted
        val action = pendingMicAction
        pendingMicAction = null
        if (granted) {
            action?.invoke()
        } else {
            onShowNotice(strings.micPermDenied)
            if (myEntry == null && action != null) onJoinCall(false, true)
        }
    }
    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        camPermissionGranted = granted
        val action = pendingCamAction
        pendingCamAction = null
        if (granted) {
            action?.invoke()
        } else {
            onShowNotice(strings.camPermDenied)
            if (myEntry == null && action != null) onJoinCall(false, !micPermissionGranted)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar(
            title = if (activeMode == CallMode.VIDEO) strings.groupVideoCall else strings.groupAudioCall,
            subtitle = "${participants.size} ${strings.participants} • ${activeMode.name}",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Super27Card(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.livekitNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (activeMode == CallMode.NONE && profile.adminAccess) {
                item {
                    Super27Card {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(strings.startCall, style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onStartCallMode(CallMode.AUDIO) },
                                    modifier = Modifier.weight(1f).testTag("start_audio_call"),
                                ) {
                                    Text(strings.groupAudioCall)
                                }
                                Button(
                                    onClick = { onStartCallMode(CallMode.VIDEO) },
                                    modifier = Modifier.weight(1f).testTag("start_video_call"),
                                ) {
                                    Text(strings.groupVideoCall)
                                }
                            }
                            OutlinedButton(
                                onClick = { onStartCallMode(CallMode.STAGE) },
                                modifier = Modifier.fillMaxWidth().testTag("start_stage_call"),
                            ) {
                                Icon(Icons.Rounded.RecordVoiceOver, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.stageMode)
                            }
                        }
                    }
                }
            } else if (myEntry == null) {
                item {
                    Super27Card {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.PhoneInTalk, null, tint = SuccessGreen, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (activeMode == CallMode.NONE) strings.activeCallBanner else "${strings.activeCallBanner} (${activeMode.name})",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        if (micPermissionGranted) {
                                            onJoinCall(false, false)
                                        } else {
                                            pendingMicAction = { onJoinCall(false, false) }
                                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    modifier = Modifier.testTag("join_audio_button"),
                                ) {
                                    Text(strings.joinCall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (camPermissionGranted) {
                                            onJoinCall(true, !micPermissionGranted)
                                        } else {
                                            pendingCamAction = { onJoinCall(true, !micPermissionGranted) }
                                            camPermLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    modifier = Modifier.testTag("join_video_button"),
                                ) {
                                    Text(strings.cameraOn)
                                }
                            }
                            if (activeMode != CallMode.STAGE) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = strings.allMembersCanSpeakHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${strings.participants} (${participants.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (profile.adminAccess && hasListeners) {
                        OutlinedButton(
                            onClick = onAllowAllSpeakers,
                            modifier = Modifier.testTag("allow_all_speakers_button"),
                        ) {
                            Icon(Icons.Rounded.Mic, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.allowAllToSpeak, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (participants.isEmpty()) {
                item { EmptyStateView(Icons.Rounded.Group, strings.participants, strings.oneGroupSubtitle) }
            } else {
                items(participants, key = { it.uid }) { participant ->
                    Super27Card {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MemberAvatar(participant.displayName, participant.avatarUrl, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(participant.displayName, style = MaterialTheme.typography.titleSmall)
                                    PillTag(
                                        participant.callRole,
                                        bg = when (participant.parsedRole) {
                                            CallRole.HOST -> DeepBlue
                                            CallRole.SPEAKER -> SuccessGreen
                                            CallRole.LISTENER -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        fg = if (participant.parsedRole == CallRole.LISTENER) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (participant.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                        contentDescription = if (participant.muted) strings.mute else strings.unmute,
                                        tint = if (participant.muted) DangerRed else SuccessGreen,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Icon(
                                        if (participant.cameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                        contentDescription = if (participant.cameraOn) strings.cameraOn else strings.cameraOff,
                                        tint = if (participant.cameraOn) DeepBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    if (participant.handRaised) {
                                        Icon(Icons.Rounded.FrontHand, contentDescription = strings.raiseHand, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                        Text(strings.raiseHand, style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                                    }
                                }
                            }
                            if (profile.adminAccess && participant.uid != profile.userId) {
                                OutlinedButton(
                                    onClick = { onPromoteSpeaker(participant.uid, participant.parsedRole == CallRole.LISTENER) },
                                ) {
                                    Text(
                                        if (participant.parsedRole == CallRole.LISTENER) "Speaker" else "Listener",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Call Control Bar
        if (myEntry != null || (profile.adminAccess && activeMode != CallMode.NONE)) {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (myEntry != null) {
                        CallControlBtn(
                            icon = if (myEntry.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = if (myEntry.muted) strings.unmute else strings.mute,
                            tint = if (myEntry.muted) MaterialTheme.colorScheme.surfaceVariant else SuccessGreen,
                            iconTint = if (myEntry.muted) MaterialTheme.colorScheme.onSurface else Color.White,
                            onClick = {
                                if (!canSelfUnmute) {
                                    onShowNotice(strings.stageUnmuteHint)
                                    return@CallControlBtn
                                }
                                val targetMuted = !myEntry.muted
                                if (!targetMuted && !micPermissionGranted) {
                                    pendingMicAction = {
                                        onUpdateControls(false, myEntry.cameraOn, myEntry.handRaised)
                                    }
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    onUpdateControls(targetMuted, myEntry.cameraOn, myEntry.handRaised)
                                }
                            },
                        )
                        CallControlBtn(
                            icon = if (myEntry.cameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                            label = if (myEntry.cameraOn) strings.cameraOff else strings.cameraOn,
                            tint = if (myEntry.cameraOn) DeepBlue else MaterialTheme.colorScheme.surfaceVariant,
                            iconTint = if (myEntry.cameraOn) Color.White else MaterialTheme.colorScheme.onSurface,
                            onClick = {
                                val targetCameraOn = !myEntry.cameraOn
                                if (targetCameraOn && !camPermissionGranted) {
                                    pendingCamAction = {
                                        onUpdateControls(myEntry.muted, true, myEntry.handRaised)
                                    }
                                    camPermLauncher.launch(Manifest.permission.CAMERA)
                                } else {
                                    onUpdateControls(myEntry.muted, targetCameraOn, myEntry.handRaised)
                                }
                            },
                        )
                        CallControlBtn(
                            icon = Icons.Rounded.FrontHand,
                            label = if (myEntry.handRaised) strings.lowerHand else strings.raiseHand,
                            tint = if (myEntry.handRaised) WarningAmber else MaterialTheme.colorScheme.surfaceVariant,
                            iconTint = if (myEntry.handRaised) Color.White else MaterialTheme.colorScheme.onSurface,
                            onClick = { onUpdateControls(myEntry.muted, myEntry.cameraOn, !myEntry.handRaised) },
                        )
                        CallControlBtn(
                            icon = Icons.Rounded.CallEnd,
                            label = strings.leaveCall,
                            tint = DangerRed,
                            iconTint = Color.White,
                            onClick = onLeaveCall,
                        )
                    }
                    if (profile.adminAccess && activeMode != CallMode.NONE) {
                        Button(
                            onClick = { onStartCallMode(CallMode.NONE) },
                            colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                            modifier = Modifier.testTag("end_call_admin_button"),
                        ) {
                            Text(strings.endCall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    iconTint: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = tint,
        modifier = Modifier.size(52.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(24.dp))
        }
    }
}
