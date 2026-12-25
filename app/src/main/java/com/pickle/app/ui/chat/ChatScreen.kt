package com.pickle.app.ui.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickle.app.data.InvitationResponse
import com.pickle.app.data.MealInvitation
import com.pickle.app.data.Message
import com.pickle.app.data.Profile
import com.pickle.app.notifications.NotificationHelper
import com.pickle.app.ui.components.OfflineBanner
import com.pickle.app.ui.components.PickleAvatar
import com.pickle.app.ui.components.PickleButton
import com.pickle.app.ui.components.PickleDangerAction
import com.pickle.app.ui.components.PickleDialog
import com.pickle.app.ui.components.PickleField
import com.pickle.app.ui.components.PickleRowDivider
import com.pickle.app.ui.components.PickleSectionTitle
import com.pickle.app.ui.components.avatarColorFor
import com.pickle.app.ui.components.mealIcon
import com.pickle.app.ui.components.responseIcon
import com.pickle.app.ui.components.responseText
import com.pickle.app.ui.components.senderColorFor
import com.pickle.app.ui.components.userColorFor
import com.pickle.app.ui.theme.PickleBreakfastEnd
import com.pickle.app.ui.theme.PickleBreakfastStart
import com.pickle.app.ui.theme.PickleBubbleIn
import com.pickle.app.ui.theme.PickleBubbleInBorder
import com.pickle.app.ui.theme.PickleBubbleInBorderDark
import com.pickle.app.ui.theme.PickleBubbleInDark
import com.pickle.app.ui.theme.PickleBubbleOut
import com.pickle.app.ui.theme.PickleBubbleOutDark
import com.pickle.app.ui.theme.PickleBubbleOutText
import com.pickle.app.ui.theme.PickleBubbleOutTextDark
import com.pickle.app.ui.theme.PickleDanger
import com.pickle.app.ui.theme.PickleDinnerEnd
import com.pickle.app.ui.theme.PickleDinnerStart
import com.pickle.app.ui.theme.PickleGreen
import com.pickle.app.ui.theme.PickleInk
import com.pickle.app.ui.theme.PickleLunchEnd
import com.pickle.app.ui.theme.PickleLunchStart
import com.pickle.app.ui.theme.PickleOnAccent
import com.pickle.app.ui.theme.PickleScrim
import com.pickle.app.ui.theme.PickleSun
import com.pickle.app.ui.theme.PickleTeaEnd
import com.pickle.app.ui.theme.PickleTeaStart
import com.pickle.app.ui.theme.PickleTick
import com.pickle.app.ui.theme.PickleTickDark
import com.pickle.app.util.ActiveChat
import com.pickle.app.util.activeTypers
import com.pickle.app.util.continuesMessageGroup
import com.pickle.app.util.formatClock
import com.pickle.app.util.formatDateHeader
import com.pickle.app.util.formatRemaining
import com.pickle.app.util.isWithinEditWindow
import com.pickle.app.util.parseTimestamp
import com.pickle.app.util.readByOthers
import com.pickle.app.util.rememberIsOnline
import com.pickle.app.util.rememberReducedMotion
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

// Calm off-centre dot lattice behind the message list; static so it costs one draw per size change.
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
    val onlineUsers by viewModel.onlineUsers.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val isOnline = rememberIsOnline()
    var wasOnline by remember { mutableStateOf(isOnline) }
    var input by rememberSaveable { mutableStateOf("") }
    var showChatInfo by remember { mutableStateOf(false) }
    var menuMessage by remember { mutableStateOf<Message?>(null) }
    var editTarget by remember { mutableStateOf<Message?>(null) }
    var deleteTarget by remember { mutableStateOf<Message?>(null) }
    var replyingTo by remember { mutableStateOf<Message?>(null) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val reducedMotion = rememberReducedMotion()
    val listState = rememberLazyListState()
    val patternDots = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.07f)
    val density = LocalDensity.current
    val keyboardOpen = WindowInsets.ime.getBottom(density) > 0

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }

    LaunchedEffect(viewModel.conversationId) {
        NotificationHelper.clearConversation(context, viewModel.conversationId)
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

    val activeTyperIds = activeTypers(state.typing, now)
    val showTyping = activeTyperIds.isNotEmpty()
    var didInitialScroll by remember { mutableStateOf(false) }
    val nearBottom by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount == 0 || lastVisible >= info.totalItemsCount - 3
        }
    }

    LaunchedEffect(items.size, showTyping) {
        if (items.isEmpty()) return@LaunchedEffect
        val lastIndex = items.lastIndex + if (showTyping) 1 else 0
        if (!didInitialScroll) {
            listState.scrollToItem(lastIndex)
            didInitialScroll = true
        } else if (nearBottom) {
            listState.animateScrollToItem(lastIndex)
        }
    }

    LaunchedEffect(keyboardOpen) {
        if (keyboardOpen && didInitialScroll && nearBottom && items.isNotEmpty()) {
            // Wait for the IME resize animation before snapping to the newest message.
            delay(280)
            listState.scrollToItem(items.lastIndex + if (showTyping) 1 else 0)
        }
    }

    LifecycleResumeEffect(showTyping) {
        if (showTyping) viewModel.startTypingSound() else viewModel.stopTypingSound()
        onPauseOrDispose { viewModel.stopTypingSound() }
    }

    val isGroup = state.conversation?.type == "group"
    val other = state.members.firstOrNull { it.id != myId }
    val allUserIds = (state.profiles.keys + state.members.map { it.id } + listOfNotNull(myId)).distinct()
    val typers = activeTyperIds
        .mapNotNull { state.profiles[it]?.displayName?.substringBefore(" ") }
    val title = if (isGroup) {
        state.conversation?.name ?: "Group"
    } else {
        other?.displayName ?: state.profiles.values.firstOrNull { it.id != myId }?.displayName ?: "Chat"
    }
    val online = other?.id in onlineUsers
    val subtitle = when {
        typers.size == 1 -> "${typers.first()} is typing…"
        typers.size > 1 -> "${typers.take(2).joinToString(", ")} are typing…"
        isGroup -> state.members.joinToString(", ") {
            if (it.id == myId) "you" else it.displayName.substringBefore(" ")
        }
        online -> "online"
        other?.isDeleted == true -> other.username.let { "@$it · deleted account" }
        else -> other?.username?.let { "@$it" } ?: ""
    }

    if (showChatInfo) {
        ChatInfoScreen(
            state = state,
            isGroup = isGroup,
            title = title,
            other = other,
            onlineUsers = onlineUsers,
            onDismiss = { showChatInfo = false },
            onRename = { viewModel.renameGroup(it) },
            onAdd = { viewModel.addMember(it) },
            onRemove = { viewModel.removeMember(it) },
            onLeave = {
                showChatInfo = false
                viewModel.leaveGroup(onBack)
            }
        )
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    ChatHeader(
                        title = title,
                        subtitle = subtitle,
                        isGroup = isGroup,
                        online = online,
                        avatarColor = other?.let { userColorFor(it.id, allUserIds) },
                        avatar = other?.avatar,
                        onBack = onBack,
                        onInfo = { showChatInfo = true }
                    )
                },
                bottomBar = {
                    ChatInputBar(
                        conversationId = viewModel.conversationId,
                        title = title,
                        isGroup = isGroup,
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
                            .padding(padding)
                            .background(MaterialTheme.colorScheme.background)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .background(MaterialTheme.colorScheme.background)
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
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(items.size, key = { index ->
                                    when (val item = items[index]) {
                                        is ChatItem.TextItem -> "m-${item.message.id}"
                                        is ChatItem.MealItem -> "i-${item.invitation.id}"
                                    }
                                }) { index ->
                                    val itemModifier = Modifier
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
                                    Column(modifier = itemModifier) {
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
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                        .padding(horizontal = 12.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        when (item) {
                                            is ChatItem.TextItem -> {
                                                val sender = state.profiles[item.message.senderId]
                                                val replyTarget = item.message.replyToId?.let { rid ->
                                                    state.messages.firstOrNull { it.id == rid }?.takeIf { it.deletedAt == null }
                                                }
                                                val replyName = replyTarget?.let {
                                                    if (it.senderId == myId) "You" else
                                                        state.profiles[it.senderId]?.displayName?.substringBefore(" ") ?: "Someone"
                                                } ?: ""
                                                MessageBubble(
                                                    message = item.message,
                                                    sender = sender,
                                                    senderBaseColor = sender?.let { userColorFor(it.id, allUserIds) }
                                                        ?: avatarColorFor(sender?.displayName ?: "Someone"),
                                                    senderOnline = sender?.id in onlineUsers,
                                                    showSender = isGroup && startsGroup,
                                                    showAvatar = isGroup && !item.message.senderId.equals(myId) && endsGroup,
                                                    reserveAvatarSpace = isGroup && !item.message.senderId.equals(myId),
                                                    isMine = item.message.senderId == myId,
                                                    isFirstInGroup = startsGroup,
                                                    isLastInGroup = endsGroup,
                                                    read = readByOthers(state.readAt, myId, item.ts),
                                                    replyTo = replyTarget,
                                                    replyToName = replyName,
                                                    onLongPress = { menuMessage = item.message },
                                                    onSwipeReply = { replyingTo = item.message }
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
                                                    onRespond = { r -> viewModel.respond(inv.id, r) },
                                                    onClose = { viewModel.closeInvitation(inv.id) }
                                                )
                                            }
                                        }
                                    }
                                }
                                if (showTyping) {
                                    item(key = "typing") {
                                        TypingBubble(
                                            reducedMotion = reducedMotion,
                                            reserveAvatarSpace = isGroup
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            menuMessage?.let { msg ->
                val isLocal = msg.id.startsWith("local-")
                val canEdit = !isLocal && msg.senderId == myId &&
                    isWithinEditWindow(parseTimestamp(msg.createdAt), now)
                val canDelete = !isLocal && msg.senderId == myId
                MessageActionOverlay(
                    canEdit = canEdit,
                    canDelete = canDelete,
                    canCopy = true,
                    onDismiss = { menuMessage = null },
                    onReply = { replyingTo = msg; menuMessage = null },
                    onEdit = { editTarget = msg; menuMessage = null },
                    onCopy = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Message", msg.body))
                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        menuMessage = null
                    },
                    onDelete = { deleteTarget = msg; menuMessage = null }
                )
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
            PickleField(
                value = text,
                onValueChange = { text = it },
                placeholder = "Message",
                singleLine = false,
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
                text = "It will be removed for everyone. You can't undo this.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun ChatHeader(
    title: String,
    subtitle: String,
    isGroup: Boolean,
    online: Boolean,
    avatarColor: Color?,
    avatar: String?,
    onBack: () -> Unit,
    onInfo: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            PickleAvatar(
                name = title,
                size = 36.dp,
                isGroup = isGroup,
                online = online && !isGroup,
                color = avatarColor,
                avatar = avatar
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onInfo) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = "Chat info",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        PickleRowDivider()
    }
}

@Composable
private fun TypingBubble(reducedMotion: Boolean, reserveAvatarSpace: Boolean) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bubbleColor = if (dark) PickleBubbleInDark else PickleBubbleIn
    val bubbleBorder = if (dark) PickleBubbleInBorderDark else PickleBubbleInBorder
    val dotColor = MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomEnd = 20.dp,
        bottomStart = 6.dp
    )
    val transition = rememberInfiniteTransition(label = "typing_dots")
    val p1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(0)
        ),
        label = "typing_dot_1"
    )
    val p2 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(140)
        ),
        label = "typing_dot_2"
    )
    val p3 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(280)
        ),
        label = "typing_dot_3"
    )
    val dots = if (reducedMotion) listOf(0.5f, 0.5f, 0.5f) else listOf(p1, p2, p3)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Typing" },
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (reserveAvatarSpace) Spacer(Modifier.width(38.dp))
        Row(
            modifier = Modifier
                .clip(shape)
                .background(bubbleColor)
                .border(1.dp, bubbleBorder, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            dots.forEach { progress ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer {
                            translationY = (progress - 0.5f) * 6.dp.toPx()
                            alpha = 0.45f + 0.55f * progress
                        }
                        .background(dotColor, CircleShape)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: Message,
    sender: Profile?,
    senderBaseColor: Color,
    senderOnline: Boolean,
    showSender: Boolean,
    showAvatar: Boolean,
    reserveAvatarSpace: Boolean,
    isMine: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    read: Boolean,
    replyTo: Message?,
    replyToName: String,
    onLongPress: (() -> Unit)? = null,
    onSwipeReply: (() -> Unit)? = null
) {
    val edited = message.editedAt != null
    val pending = message.id.startsWith("local-")
    val showMeta = isLastInGroup || edited || pending
    val a11yLabel = if (!showSender && !isMine) {
        "${sender?.displayName ?: "Someone"}: ${message.body}"
    } else null
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bubbleColor = if (isMine) {
        if (dark) PickleBubbleOutDark else PickleBubbleOut
    } else {
        if (dark) PickleBubbleInDark else PickleBubbleIn
    }
    val bubbleText = if (isMine) {
        if (dark) PickleBubbleOutTextDark else PickleBubbleOutText
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val bubbleBorder = if (isMine) null else if (dark) PickleBubbleInBorderDark else PickleBubbleInBorder
    val quoteAccent = if (!isMine) MaterialTheme.colorScheme.primary else PickleSun
    val senderColor = senderColorFor(senderBaseColor, dark)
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
    val outer = 20.dp
    val inner = 8.dp
    val bubbleShape = RoundedCornerShape(
        topStart = if (isMine) outer else if (isFirstInGroup) outer else inner,
        topEnd = if (isMine) (if (isFirstInGroup) outer else inner) else outer,
        bottomStart = if (isMine) outer else if (isLastInGroup) 6.dp else inner,
        bottomEnd = if (isMine) (if (isLastInGroup) 6.dp else inner) else outer
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (a11yLabel != null) {
                    Modifier.semantics(mergeDescendants = true) { contentDescription = a11yLabel }
                } else Modifier
            )
    ) {
        val avatarSize = 32.dp
        val avatarSlot = avatarSize + 6.dp
        val bubbleMax = maxWidth * 0.78f - if (reserveAvatarSpace) avatarSlot else 0.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            if (showAvatar) {
                PickleAvatar(
                    name = sender?.displayName ?: "?",
                    size = avatarSize,
                    color = senderBaseColor,
                    online = senderOnline,
                    avatar = sender?.avatar
                )
                Spacer(Modifier.width(6.dp))
            } else if (reserveAvatarSpace) {
                Spacer(Modifier.width(avatarSlot))
            }
            Column(
                modifier = Modifier.widthIn(max = bubbleMax),
                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
            ) {
            Box {
            if (onSwipeReply != null) {
                Box(
                    modifier = Modifier
                        .align(if (isMine) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(start = if (isMine) 0.dp else 10.dp, end = if (isMine) 10.dp else 0.dp)
                        .size(26.dp)
                        .alpha((abs(swipeOffset) / swipeThreshold).coerceIn(0f, 1f))
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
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
                .padding(horizontal = 13.dp, vertical = 8.dp)
            Column(
                modifier = bubbleModifier,
                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
            ) {
                if (showSender && !isMine) {
                    Text(
                        text = sender?.displayName ?: "Someone",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = senderColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 1.dp)
                    )
                }
                if (message.replyToId != null && replyTo != null && replyTo.deletedAt == null) {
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
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = replyToName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = bubbleText.copy(alpha = 0.9f)
                            )
                            Text(
                                text = replyTo.body,
                                fontSize = 12.sp,
                                color = bubbleText.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                }
                Text(
                    text = message.body,
                    color = bubbleText,
                    fontSize = 15.sp,
                    lineHeight = 20.sp
                )
                if (showMeta) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 2.dp)
                    ) {
                        if (pending) {
                            Icon(
                                Icons.Filled.Schedule,
                                contentDescription = "Waiting to send",
                                tint = bubbleText.copy(alpha = 0.65f),
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                        }
                        Text(
                            text = formatClock(parseTimestamp(message.createdAt)) +
                                if (edited) " edited" else "",
                            fontSize = 11.sp,
                            fontStyle = if (edited) FontStyle.Italic else null,
                            color = bubbleText.copy(alpha = 0.7f)
                        )
                        if (isMine && !pending) {
                            Spacer(Modifier.width(3.dp))
                            Icon(
                                imageVector = if (read) Icons.Filled.DoneAll else Icons.Filled.Done,
                                contentDescription = if (read) "Read" else "Sent",
                                tint = if (read) {
                                    if (dark) PickleTickDark else PickleTick
                                } else {
                                    bubbleText.copy(alpha = 0.6f)
                                },
                                modifier = Modifier.size(14.dp)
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
    onRespond: (String) -> Unit,
    onClose: () -> Unit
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
                .clip(RoundedCornerShape(22.dp))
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
                        fontWeight = FontWeight.ExtraBold,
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
        "breakfast" -> listOf(PickleBreakfastStart, PickleBreakfastEnd)
        "lunch" -> listOf(PickleLunchStart, PickleLunchEnd)
        "tea" -> listOf(PickleTeaStart, PickleTeaEnd)
        else -> listOf(PickleDinnerStart, PickleDinnerEnd)
    }
    val myResponse = responses.firstOrNull { it.userId == myId }?.response
    val reduced = rememberReducedMotion()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(gradient))
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = mealIcon(invitation.mealType),
                    contentDescription = null,
                    tint = PickleOnAccent,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isMine) "Your $meal plan is on!" else "Let's go for ${invitation.mealType}!",
                        color = PickleOnAccent,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "$who · ${formatRemaining(expiresAt, now)}",
                        color = PickleOnAccent.copy(alpha = 0.94f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (isMine) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(PickleOnAccent.copy(alpha = 0.20f))
                            .clickable(enabled = online) { onClose() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = PickleOnAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Close",
                            color = PickleOnAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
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
                        val tint = if (selected) PickleInk else PickleOnAccent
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
                                    if (selected) PickleOnAccent else PickleOnAccent.copy(alpha = 0.20f)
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
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (responses.isNotEmpty()) {
                ResponseSummary(responses, profiles, myId, options, PickleOnAccent)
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
    title: String,
    isGroup: Boolean,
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
    var showMeals by rememberSaveable { mutableStateOf(false) }
    val canSend = online && input.isNotBlank()

    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            PickleRowDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(top = 10.dp, bottom = 12.dp)
            ) {
                if (replyingTo != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(IntrinsicSize.Min)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Column(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Replying to $replyingToName",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = replyingTo.body,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = onCancelReply, modifier = Modifier.size(30.dp)) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Cancel reply",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (showMeals) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MealChip("Tea", mealIcon("tea"), enabled = online && !sendingInvite) {
                            onInvite("tea"); showMeals = false
                        }
                        MealChip("Breakfast", mealIcon("breakfast"), enabled = online && !sendingInvite) {
                            onInvite("breakfast"); showMeals = false
                        }
                        MealChip("Lunch", mealIcon("lunch"), enabled = online && !sendingInvite) {
                            onInvite("lunch"); showMeals = false
                        }
                        MealChip("Dinner", mealIcon("dinner"), enabled = online && !sendingInvite) {
                            onInvite("dinner"); showMeals = false
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showMeals = !showMeals },
                        enabled = online && !sendingInvite,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (showMeals) Icons.Filled.Close else Icons.Filled.Add,
                            contentDescription = if (showMeals) "Close meal plans" else "Send meal plan",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        BasicTextField(
                            value = input,
                            onValueChange = onInputChange,
                            enabled = online,
                            maxLines = 4,
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .padding(horizontal = 16.dp, vertical = 11.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (input.isEmpty()) {
                                        Text(
                                            text = if (!online) "You're offline"
                                            else if (isGroup) "Message $title" else "Message",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 15.sp
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = onSendMessage,
                        enabled = canSend,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MealChip(label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled) { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MessageActionOverlay(
    canEdit: Boolean,
    canDelete: Boolean,
    canCopy: Boolean,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PickleScrim.copy(alpha = 0.8f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(
            modifier = Modifier
                .padding(end = 20.dp)
                .width(210.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 6.dp)
        ) {
            MenuAction("Reply", MaterialTheme.colorScheme.onSurface, onReply)
            if (canEdit) MenuAction("Edit", MaterialTheme.colorScheme.onSurface, onEdit)
            if (canCopy) MenuAction("Copy", MaterialTheme.colorScheme.onSurface, onCopy)
            if (canDelete) MenuAction("Delete", MaterialTheme.colorScheme.error, onDelete)
        }
    }
}

@Composable
private fun MenuAction(label: String, color: Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = color,
        fontSize = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@Composable
private fun ChatInfoScreen(
    state: ChatUiState,
    isGroup: Boolean,
    title: String,
    other: Profile?,
    onlineUsers: Set<String>,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onLeave: () -> Unit
) {
    var name by remember(state.conversation?.id) { mutableStateOf(state.conversation?.name ?: "") }
    var confirmLeave by remember { mutableStateOf(false) }
    var memberToRemove by remember { mutableStateOf<Profile?>(null) }
    val memberIds = state.members.map { it.id }.toSet()
    val addable = state.allProfiles.filter { it.id !in memberIds }
    val allUserIds = (state.allProfiles.map { it.id } + state.members.map { it.id } + listOfNotNull(state.myId)).distinct()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = if (isGroup) "Group info" else "Chat info",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        PickleRowDivider()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PickleAvatar(
                name = title,
                size = 76.dp,
                isGroup = isGroup,
                online = !isGroup && other?.id in onlineUsers,
                color = if (isGroup) null else other?.let { userColorFor(it.id, allUserIds) },
                avatar = other?.avatar
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (isGroup) title else other?.displayName ?: title,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (isGroup) "${state.members.size} members"
                else other?.let { p ->
                    "@${p.username}" + if (p.isDeleted) " · deleted account" else ""
                } ?: "",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state.error != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = state.error ?: "",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp
                )
            }

            if (isGroup) {
                Spacer(Modifier.height(20.dp))
                PickleField(
                    label = "Group name",
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                PickleButton(
                    text = "Save name",
                    onClick = { onRename(name) },
                    enabled = name.isNotBlank()
                )
            }

            Spacer(Modifier.height(18.dp))
            PickleRowDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isGroup) "Invite code" else "Username",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (isGroup) "PICKLE2026" else "@${other?.username ?: ""}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = if (isGroup) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface
                )
            }
            PickleRowDivider()

            if (isGroup) {
                Spacer(Modifier.height(18.dp))
                PickleSectionTitle("Members", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                state.members.forEach { member ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PickleAvatar(
                            name = member.displayName,
                            size = 36.dp,
                            online = member.id in onlineUsers,
                            color = userColorFor(member.id, allUserIds),
                            avatar = member.avatar
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.displayName + if (member.id == state.myId) " (you)" else "",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            if (member.isDeleted) {
                                Text(
                                    text = "@${member.username} · deleted account",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (member.id != state.myId) {
                            IconButton(
                                onClick = { memberToRemove = member },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonRemove,
                                    contentDescription = "Remove ${member.displayName}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                if (addable.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    PickleSectionTitle("Add someone", modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    addable.forEach { profile ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PickleAvatar(
                                name = profile.displayName,
                                size = 36.dp,
                                online = profile.id in onlineUsers,
                                color = userColorFor(profile.id, allUserIds),
                                avatar = profile.avatar
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = profile.displayName,
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            IconButton(
                                onClick = { onAdd(profile.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonAdd,
                                    contentDescription = "Add ${profile.displayName}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                PickleRowDivider()
                Spacer(Modifier.height(6.dp))
                PickleDangerAction(
                    text = "Leave group",
                    icon = Icons.AutoMirrored.Filled.Logout,
                    onClick = { confirmLeave = true }
                )
            }
        }
    }

    memberToRemove?.let { member ->
        PickleDialog(
            onDismiss = { memberToRemove = null },
            title = "Remove ${member.displayName.substringBefore(" ")}?",
            icon = Icons.Filled.PersonRemove,
            iconTint = PickleDanger,
            confirmText = "Remove",
            confirmColor = PickleDanger,
            onConfirm = {
                memberToRemove = null
                onRemove(member.id)
            },
            dismissText = "Cancel"
        ) {
            Text(
                text = "They'll be removed from this group and won't see new messages.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    if (confirmLeave) {
        PickleDialog(
            onDismiss = { confirmLeave = false },
            title = "Leave group?",
            icon = Icons.AutoMirrored.Filled.Logout,
            iconTint = PickleDanger,
            confirmText = "Leave",
            confirmColor = PickleDanger,
            onConfirm = {
                confirmLeave = false
                onLeave()
            },
            dismissText = "Cancel"
        ) {
            Text(
                text = "You'll stop receiving messages from this group.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
