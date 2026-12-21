package com.pickle.app.ui.chat

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pickle.app.data.InvitationResponse
import com.pickle.app.data.MealInvitation
import com.pickle.app.data.Message
import com.pickle.app.data.Profile
import com.pickle.app.ui.components.OfflineBanner
import com.pickle.app.ui.components.PickleAvatar
import com.pickle.app.ui.components.PickleDialog
import com.pickle.app.ui.components.mealIcon
import com.pickle.app.ui.components.responseIcon
import com.pickle.app.ui.components.responseText
import com.pickle.app.ui.theme.PickleCoral
import com.pickle.app.ui.theme.PickleBubbleIn
import com.pickle.app.ui.theme.PickleBubbleInBorder
import com.pickle.app.ui.theme.PickleBubbleInBorderDark
import com.pickle.app.ui.theme.PickleBubbleInDark
import com.pickle.app.ui.theme.PickleBubbleOut
import com.pickle.app.ui.theme.PickleBubbleOutDark
import com.pickle.app.ui.theme.PickleBubbleOutText
import com.pickle.app.ui.theme.PickleBubbleOutTextDark
import com.pickle.app.ui.theme.PickleGreen
import com.pickle.app.ui.theme.PickleInk
import com.pickle.app.ui.theme.PickleDanger
import com.pickle.app.ui.theme.PickleLilac
import com.pickle.app.ui.theme.PickleSky
import com.pickle.app.ui.theme.PickleSun
import com.pickle.app.util.ActiveChat
import com.pickle.app.util.rememberIsOnline
import com.pickle.app.util.rememberReducedMotion
import com.pickle.app.util.activeTypers
import com.pickle.app.util.continuesMessageGroup
import com.pickle.app.util.formatClock
import com.pickle.app.util.formatDateHeader
import com.pickle.app.util.formatRemaining
import com.pickle.app.util.isWithinEditWindow
import com.pickle.app.util.parseTimestamp
import com.pickle.app.util.readByOthers
import kotlinx.coroutines.delay
import kotlin.math.abs

private sealed interface ChatItem {
    val ts: Long
    data class TextItem(val message: Message, override val ts: Long) : ChatItem
    data class MealItem(val invitation: MealInvitation, override val ts: Long) : ChatItem
}

private fun ChatItem.TextItem.joinsPrevious(prev: ChatItem?): Boolean =
    prev is ChatItem.TextItem &&
        continuesMessageGroup(prev.message.senderId, prev.ts, message.senderId, ts)

private fun ChatItem.TextItem.joinsNext(next: ChatItem?): Boolean =
    next is ChatItem.TextItem &&
        continuesMessageGroup(message.senderId, ts, next.message.senderId, next.ts)

// Calm off-centre dot lattice; static so it costs one draw per size change.
private fun DrawScope.drawCalmPattern(color: Color) {
    val step = 30.dp.toPx()
    val dot = 1.5.dp.toPx()
    var y = step / 2
    var row = 0
    while (y < size.height) {
        var x = if (row % 2 == 0) step / 2 else step
        while (x < size.width) {
            drawCircle(color = color, radius = dot, center = Offset(x, y))
            x += step
        }
        y += step
        row++
    }
}

@Composable
fun ChatScreen(
    onBack: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val isOnline = rememberIsOnline()
    var wasOnline by remember { mutableStateOf(isOnline) }
    var input by rememberSaveable { mutableStateOf("") }
    var showGroupInfo by remember { mutableStateOf(false) }
    var menuMessage by remember { mutableStateOf<Message?>(null) }
    var editTarget by remember { mutableStateOf<Message?>(null) }
    var deleteTarget by remember { mutableStateOf<Message?>(null) }
    var replyingTo by remember { mutableStateOf<Message?>(null) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val reducedMotion = rememberReducedMotion()
    val listState = rememberLazyListState()
    val patternDots = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.07f)

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }

    LaunchedEffect(isOnline) {
        if (isOnline && !wasOnline) viewModel.load()
        wasOnline = isOnline
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    DisposableEffect(viewModel.conversationId) {
        ActiveChat.conversationId = viewModel.conversationId
        onDispose {
            if (ActiveChat.conversationId == viewModel.conversationId) ActiveChat.conversationId = null
        }
    }

    val myId = state.myId
    val items = remember(state.messages, state.invitations) {
        buildList<ChatItem> {
            state.messages.forEach { add(ChatItem.TextItem(it, parseTimestamp(it.createdAt))) }
            state.invitations.forEach { add(ChatItem.MealItem(it, parseTimestamp(it.createdAt))) }
        }.sortedBy { it.ts }
    }

    LaunchedEffect(items.size) {
        if (items.isNotEmpty()) listState.animateScrollToItem(items.lastIndex)
    }

    val isGroup = state.conversation?.type == "group"
    val other = state.members.firstOrNull { it.id != myId }
    val typers = activeTypers(state.typing, now)
        .mapNotNull { state.profiles[it]?.displayName?.substringBefore(" ") }
    val title = if (isGroup) {
        state.conversation?.name ?: "Group"
    } else {
        other?.displayName ?: state.profiles.values.firstOrNull { it.id != myId }?.displayName ?: "Chat"
    }
    val subtitle = when {
        typers.size == 1 -> "${typers.first()} is typing…"
        typers.size > 1 -> "${typers.take(2).joinToString(", ")} are typing…"
        isGroup -> "${state.members.size} pickle pals"
        else -> other?.username?.let { "@$it" } ?: ""
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            ChatHeader(
                title = title,
                subtitle = subtitle,
                isGroup = isGroup,
                onBack = onBack,
                onInfo = { showGroupInfo = true }
            )
        },
        bottomBar = {
            ChatInputBar(
                conversationId = viewModel.conversationId,
                input = input,
                online = isOnline,
                replyingTo = replyingTo,
                replyingToName = replyingTo?.let { msg ->
                    if (msg.senderId == myId) "You" else
                        state.profiles[msg.senderId]?.displayName?.substringBefore(" ") ?: "Someone"
                } ?: "",
                onCancelReply = { replyingTo = null },
                onInputChange = { input = it; viewModel.setTyping(it.isNotBlank()) },
                sendingInvite = state.sending,
                onSendMessage = {
                    if (input.isNotBlank() && isOnline) {
                        viewModel.sendMessage(input, replyingTo?.id)
                        input = ""
                        replyingTo = null
                    }
                },
                onInvite = { meal -> if (isOnline) viewModel.sendInvitation(meal) }
            )
        }
    ) { padding ->
        if (state.loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Loading chat…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .drawBehind { drawCalmPattern(patternDots) }
            ) {
                if (!isOnline) {
                    OfflineBanner("You're offline. Messages will appear when you reconnect.")
                }
                if (!isOnline && items.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Filled.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text("You're offline", fontWeight = FontWeight.ExtraBold)
                            Text(
                                "Reconnect to load this chat.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        items(items.size, key = { index ->
                            when (val item = items[index]) {
                                is ChatItem.TextItem -> "m-${item.message.id}"
                                is ChatItem.MealItem -> "i-${item.invitation.id}"
                            }
                        }) { index ->
                            val itemModifier = Modifier.animateItem(
                                fadeInSpec = if (reducedMotion) null else tween(220),
                                placementSpec = if (reducedMotion) null else spring(stiffness = Spring.StiffnessMediumLow),
                                fadeOutSpec = if (reducedMotion) null else tween(150)
                            )
                            val item = items[index]
                            val previousTs = items.getOrNull(index - 1)?.ts
                            val showDateHeader = previousTs == null ||
                                formatDateHeader(item.ts) != formatDateHeader(previousTs)
                            val startsGroup = when (item) {
                                is ChatItem.TextItem -> !item.joinsPrevious(items.getOrNull(index - 1))
                                is ChatItem.MealItem -> true
                            }
                            val endsGroup = when (item) {
                                is ChatItem.TextItem -> !item.joinsNext(items.getOrNull(index + 1))
                                is ChatItem.MealItem -> true
                            }
                            Column(modifier = itemModifier.padding(top = if (startsGroup) 8.dp else 0.dp)) {
                                if (showDateHeader) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = formatDateHeader(item.ts),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                when (item) {
                                    is ChatItem.TextItem -> {
                                        val sender = state.profiles[item.message.senderId]
                                        val replyTarget = item.message.replyToId?.let { rid ->
                                            state.messages.firstOrNull { it.id == rid }
                                        }
                                        val replyName = replyTarget?.let {
                                            if (it.senderId == myId) "You" else
                                                state.profiles[it.senderId]?.displayName?.substringBefore(" ") ?: "Someone"
                                        } ?: ""
                                        MessageBubble(
                                            message = item.message,
                                            sender = sender,
                                            showSender = isGroup && startsGroup,
                                            isMine = item.message.senderId == myId,
                                            isFirstInGroup = startsGroup,
                                            isLastInGroup = endsGroup,
                                            read = readByOthers(state.readAt, myId, item.ts),
                                            replyTo = replyTarget,
                                            replyToName = replyName,
                                            onLongPress = if (item.message.deletedAt == null) ({ menuMessage = item.message }) else null,
                                            onSwipeReply = if (item.message.deletedAt == null) ({ replyingTo = item.message }) else null
                                        )
                                    }
                                    is ChatItem.MealItem -> {
                                        val inv = item.invitation
                                        val sender = state.profiles[inv.senderId]
                                        MealCard(
                                            invitation = inv,
                                            senderName = sender?.displayName ?: "Someone",
                                            isMine = inv.senderId == myId,
                                            responses = state.responses[inv.id].orEmpty(),
                                            profiles = state.profiles,
                                            myId = myId,
                                            online = isOnline,
                                            now = now,
                                            onRespond = { r -> viewModel.respond(inv.id, r) }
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

    menuMessage?.let { msg ->
        PickleDialog(
            onDismiss = { menuMessage = null },
            title = "Message options",
            icon = Icons.Filled.MoreVert,
            dismissText = "Cancel"
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { replyingTo = msg; menuMessage = null }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Reply,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("Reply", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Message", msg.body))
                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        menuMessage = null
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("Copy text", fontWeight = FontWeight.SemiBold)
                }
            }
            if (msg.senderId == myId && msg.deletedAt == null &&
                isWithinEditWindow(parseTimestamp(msg.createdAt), now)
            ) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { editTarget = msg; menuMessage = null }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("Edit message", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PickleDanger,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { deleteTarget = msg; menuMessage = null }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Delete message",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    editTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.body) }
        PickleDialog(
            onDismiss = { editTarget = null },
            title = "Edit message",
            icon = Icons.Filled.Edit,
            confirmText = "Save",
            onConfirm = {
                if (text.isNotBlank()) {
                    viewModel.editMessage(target.id, text)
                    editTarget = null
                }
            },
            confirmEnabled = text.isNotBlank() && text != target.body,
            dismissText = "Cancel"
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Message") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    deleteTarget?.let { target ->
        PickleDialog(
            onDismiss = { deleteTarget = null },
            title = "Delete message?",
            icon = Icons.Filled.Delete,
            iconTint = PickleDanger,
            confirmText = "Delete",
            confirmColor = PickleDanger,
            onConfirm = {
                viewModel.deleteMessage(target.id)
                deleteTarget = null
            },
            dismissText = "Cancel"
        ) {
            Text(
                text = "It will show as deleted for everyone. You can't undo this.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    if (showGroupInfo && isGroup) {
        GroupInfoDialog(
            state = state,
            onDismiss = { showGroupInfo = false },
            onRename = { viewModel.renameGroup(it) },
            onAdd = { viewModel.addMember(it) },
            onRemove = { viewModel.removeMember(it) },
            onLeave = {
                showGroupInfo = false
                viewModel.leaveGroup(onBack)
            }
        )
    }
}

@Composable
private fun ChatHeader(
    title: String,
    subtitle: String,
    isGroup: Boolean,
    onBack: () -> Unit,
    onInfo: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            PickleAvatar(name = title, size = 38.dp, icon = if (isGroup) Icons.Filled.Groups else null)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isGroup) {
                IconButton(onClick = onInfo) {
                    Icon(
                        Icons.Filled.Groups,
                        contentDescription = "Group info",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: Message,
    sender: Profile?,
    showSender: Boolean,
    isMine: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    read: Boolean,
    replyTo: Message?,
    replyToName: String,
    onLongPress: (() -> Unit)? = null,
    onSwipeReply: (() -> Unit)? = null
) {
    val deleted = message.deletedAt != null
    val edited = message.editedAt != null && !deleted
    val pending = message.id.startsWith("local-")
    val showMeta = isLastInGroup || edited || pending
    val a11yLabel = if (!showSender && !isMine) {
        "${sender?.displayName ?: "Someone"}: ${if (deleted) "This message was deleted" else message.body}"
    } else null
    val dark = isSystemInDarkTheme()
    val bubbleColor = when {
        deleted -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        isMine -> if (dark) PickleBubbleOutDark else PickleBubbleOut
        else -> if (dark) PickleBubbleInDark else PickleBubbleIn
    }
    val bubbleText = when {
        deleted -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        isMine -> if (dark) PickleBubbleOutTextDark else PickleBubbleOutText
        else -> MaterialTheme.colorScheme.onSurface
    }
    val bubbleBorder = when {
        deleted || isMine -> null
        dark -> PickleBubbleInBorderDark
        else -> PickleBubbleInBorder
    }
    val quoteAccent = when {
        !isMine -> PickleGreen
        dark -> PickleCoral
        else -> PickleSun
    }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val reduced = rememberReducedMotion()
    var swipeOffset by remember(message.id) { mutableFloatStateOf(0f) }
    val swipeThreshold = with(density) { 56.dp.toPx() }
    val swipeLimit = with(density) { 80.dp.toPx() }
    val dragState = rememberDraggableState { delta ->
        swipeOffset = if (isMine) {
            (swipeOffset + delta * 0.6f).coerceIn(-swipeLimit, 0f)
        } else {
            (swipeOffset + delta * 0.6f).coerceIn(0f, swipeLimit)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (a11yLabel != null) {
                    Modifier.semantics(mergeDescendants = true) { contentDescription = a11yLabel }
                } else Modifier
            ),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        if (showSender && !isMine) {
            Text(
                text = sender?.displayName ?: "Someone",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
            )
        }
        val outer = 20.dp
        val inner = 8.dp
        val bubbleShape = RoundedCornerShape(
            topStart = if (isMine) outer else if (isFirstInGroup) outer else inner,
            topEnd = if (isMine) (if (isFirstInGroup) outer else inner) else outer,
            bottomStart = if (isMine) outer else if (isLastInGroup) 6.dp else inner,
            bottomEnd = if (isMine) (if (isLastInGroup) 6.dp else inner) else outer
        )
        Box {
            if (onSwipeReply != null) {
                Icon(
                    Icons.AutoMirrored.Filled.Reply,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(if (isMine) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(start = if (isMine) 0.dp else 10.dp, end = if (isMine) 10.dp else 0.dp)
                        .size(18.dp)
                        .alpha((abs(swipeOffset) / swipeThreshold).coerceIn(0f, 1f))
                )
            }
            val bubbleModifier = Modifier
                .graphicsLayer { translationX = swipeOffset }
                .then(
                    if (onSwipeReply != null) {
                        Modifier.draggable(
                            state = dragState,
                            orientation = Orientation.Horizontal,
                            onDragStopped = {
                                val triggered = if (isMine) {
                                    swipeOffset <= -swipeThreshold
                                } else {
                                    swipeOffset >= swipeThreshold
                                }
                                if (triggered) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSwipeReply()
                                }
                                animate(
                                    initialValue = swipeOffset,
                                    targetValue = 0f,
                                    animationSpec = if (reduced) snap() else spring(stiffness = Spring.StiffnessMediumLow)
                                ) { value, _ -> swipeOffset = value }
                            }
                        )
                    } else Modifier
                )
                .clip(bubbleShape)
                .background(bubbleColor)
                .let { base ->
                    if (bubbleBorder != null) base.border(1.dp, bubbleBorder, bubbleShape) else base
                }
                .let { base ->
                    if (onLongPress != null) {
                        base.combinedClickable(onClick = {}, onLongClick = onLongPress)
                    } else base
                }
                .padding(horizontal = 14.dp, vertical = 9.dp)
            Box(modifier = bubbleModifier) {
                Column {
                    if (!deleted && message.replyToId != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bubbleText.copy(alpha = 0.12f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(quoteAccent)
                            )
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Replying to $replyToName",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = bubbleText.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = when {
                                        replyTo == null -> "Original message unavailable"
                                        replyTo.deletedAt != null -> "This message was deleted"
                                        else -> replyTo.body
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bubbleText.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        text = if (deleted) "This message was deleted" else message.body,
                        color = bubbleText,
                        style = MaterialTheme.typography.bodyLarge,
                        fontStyle = if (deleted) androidx.compose.ui.text.font.FontStyle.Italic else null
                    )
                }
            }
        }
        if (showMeta) {
            val metaColor = MaterialTheme.colorScheme.onSurfaceVariant
                .copy(alpha = if (deleted) 0.55f else 1f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                if (pending) {
                    Icon(
                        Icons.Filled.Schedule,
                        contentDescription = "Waiting to send",
                        tint = metaColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                }
                Text(
                    text = formatClock(parseTimestamp(message.createdAt)) +
                        if (edited) " · edited" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = metaColor
                )
                if (isMine && !pending) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (read) Icons.Filled.DoneAll else Icons.Filled.Done,
                        contentDescription = if (read) "Read" else "Sent",
                        tint = if (read) PickleGreen else metaColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MealCard(
    invitation: MealInvitation,
    senderName: String,
    isMine: Boolean,
    responses: List<InvitationResponse>,
    profiles: Map<String, Profile>,
    myId: String?,
    online: Boolean,
    now: Long,
    onRespond: (String) -> Unit
) {
    val expiresAt = parseTimestamp(invitation.expiresAt)
    val expired = expiresAt <= now
    val meal = invitation.mealType.replaceFirstChar { it.uppercase() }
    val who = if (isMine) "You" else senderName
    val options = listOf("going", "maybe", "not_going", "wait_for_me")

    if (expired) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = mealIcon(invitation.mealType),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$meal invitation expired",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "$who · Sent ${formatClock(parseTimestamp(invitation.createdAt))} · Expired ${formatClock(expiresAt)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            if (responses.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                ResponseSummary(responses, profiles, myId, options, MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Cancel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "This plan is closed. Start a new one below.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        return
    }

    val gradient = when (invitation.mealType) {
        "breakfast" -> listOf(Color(0xFF7C4A00), Color(0xFF9A5F00))
        "lunch" -> listOf(Color(0xFFA93327), Color(0xFFBF4334))
        "tea" -> listOf(Color(0xFF0F5B52), Color(0xFF1B7A6E))
        else -> listOf(Color(0xFF40348F), Color(0xFF5A4ABB))
    }
    val myResponse = responses.firstOrNull { it.userId == myId }?.response
    val reduced = rememberReducedMotion()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(gradient))
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = mealIcon(invitation.mealType),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isMine) "Your $meal plan is on!" else "Let's go for ${invitation.mealType}!",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "$who · ${formatRemaining(expiresAt, now)}",
                        color = Color.White.copy(alpha = 0.94f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            options.chunked(2).forEach { rowOptions ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowOptions.forEach { key ->
                        val selected = myResponse == key
                        val tint = if (selected) PickleInk else Color.White
                        val chipScale by animateFloatAsState(
                            targetValue = if (selected) 1.03f else 1f,
                            animationSpec = if (reduced) snap() else spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "chip_scale"
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer {
                                    scaleX = chipScale
                                    scaleY = chipScale
                                }
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) Color.White else Color.White.copy(alpha = 0.20f)
                                )
                                .clickable(enabled = online && myId != null) { onRespond(key) }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = responseIcon(key),
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = responseText(key, short = true),
                                color = tint,
                                fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (responses.isNotEmpty()) {
                ResponseSummary(responses, profiles, myId, options, Color.White)
            }
        }
    }
}

@Composable
private fun ResponseSummary(
    responses: List<InvitationResponse>,
    profiles: Map<String, Profile>,
    myId: String?,
    options: List<String>,
    color: Color
) {
    val grouped = responses.groupBy { it.response }
    options.forEach { key ->
        val people = grouped[key].orEmpty().mapNotNull { r ->
            val n = profiles[r.userId]?.displayName?.substringBefore(" ") ?: "?"
            if (r.userId == myId) "You" else n
        }
        if (people.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = responseIcon(key),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "${responseText(key)} (${people.size}): ${people.joinToString(", ")}",
                    color = color,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun ChatInputBar(
    conversationId: String,
    input: String,
    online: Boolean,
    replyingTo: Message?,
    replyingToName: String,
    onCancelReply: () -> Unit,
    onInputChange: (String) -> Unit,
    sendingInvite: Boolean,
    onSendMessage: () -> Unit,
    onInvite: (String) -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MealChip("Tea", mealIcon("tea"), enabled = online && !sendingInvite) { onInvite("tea") }
                MealChip("Breakfast", mealIcon("breakfast"), enabled = online && !sendingInvite) { onInvite("breakfast") }
                MealChip("Lunch", mealIcon("lunch"), enabled = online && !sendingInvite) { onInvite("lunch") }
                MealChip("Dinner", mealIcon("dinner"), enabled = online && !sendingInvite) { onInvite("dinner") }
            }
            Spacer(Modifier.height(8.dp))
            if (replyingTo != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 10.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            Text(
                                text = "Replying to $replyingToName",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = replyingTo.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onCancelReply, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Cancel reply",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    placeholder = { Text(if (online) "Type a message" else "You're offline") },
                    enabled = online,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    maxLines = 4
                )
                Spacer(Modifier.width(6.dp))
                val canSend = online && input.isNotBlank()
                IconButton(
                    onClick = onSendMessage,
                    enabled = canSend,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (canSend) PickleGreen else MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MealChip(label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled) { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun GroupInfoDialog(
    state: ChatUiState,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onLeave: () -> Unit
) {
    var name by remember { mutableStateOf(state.conversation?.name ?: "") }
    val memberIds = state.members.map { it.id }.toSet()
    val addable = state.allProfiles.filter { it.id !in memberIds }

    PickleDialog(
        onDismiss = onDismiss,
        title = "Group details",
        icon = Icons.Filled.Groups,
        dismissText = "Done",
        onDismissAction = onDismiss
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 400.dp)
                .verticalScroll(rememberScrollState())
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Group name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onRename(name) },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PickleGreen,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save name", fontWeight = FontWeight.Bold) }

            Spacer(Modifier.height(18.dp))
            Text("People (${state.members.size})", fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            state.members.forEach { member ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PickleAvatar(name = member.displayName, size = 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = member.displayName + if (member.id == state.myId) " (you)" else "",
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.SemiBold
                    )
                    if (member.id != state.myId) {
                        Button(
                            onClick = { onRemove(member.id) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PickleDanger,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Remove", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (addable.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("Add someone", fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                addable.forEach { profile ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PickleAvatar(name = profile.displayName, size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(profile.displayName, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { onAdd(profile.id) }) {
                            Text("Add", color = PickleGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onLeave,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PickleDanger,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    Icons.Filled.Logout,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Leave group", fontWeight = FontWeight.Bold)
            }
        }
    }
}
