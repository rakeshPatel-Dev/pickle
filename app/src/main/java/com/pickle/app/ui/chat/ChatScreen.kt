package com.pickle.app.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pickle.app.data.InvitationResponse
import com.pickle.app.data.MealInvitation
import com.pickle.app.data.Message
import com.pickle.app.data.Profile
import com.pickle.app.ui.components.PickleAvatar
import com.pickle.app.ui.components.mealIcon
import com.pickle.app.ui.components.responseIcon
import com.pickle.app.ui.components.responseText
import com.pickle.app.ui.theme.PickleCoral
import com.pickle.app.ui.theme.PickleGreen
import com.pickle.app.ui.theme.PickleInk
import com.pickle.app.ui.theme.PickleLilac
import com.pickle.app.ui.theme.PickleSky
import com.pickle.app.ui.theme.PickleSun
import com.pickle.app.util.ActiveChat
import com.pickle.app.util.formatClock
import com.pickle.app.util.formatRemaining
import com.pickle.app.util.parseTimestamp
import kotlinx.coroutines.delay

private sealed interface ChatItem {
    val ts: Long
    data class TextItem(val message: Message, override val ts: Long) : ChatItem
    data class MealItem(val invitation: MealInvitation, override val ts: Long) : ChatItem
}

@Composable
fun ChatScreen(
    onBack: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var input by rememberSaveable { mutableStateOf("") }
    var showGroupInfo by remember { mutableStateOf(false) }
    var menuMessage by remember { mutableStateOf<Message?>(null) }
    var editTarget by remember { mutableStateOf<Message?>(null) }
    var deleteTarget by remember { mutableStateOf<Message?>(null) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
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
    val title = if (isGroup) {
        state.conversation?.name ?: "Group"
    } else {
        other?.displayName ?: state.profiles.values.firstOrNull { it.id != myId }?.displayName ?: "Chat"
    }
    val subtitle = if (isGroup) {
        "${state.members.size} pickle pals"
    } else {
        other?.username?.let { "@$it" } ?: ""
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
                onInputChange = { input = it },
                sendingInvite = state.sending,
                onSendMessage = {
                    if (input.isNotBlank()) {
                        viewModel.sendMessage(input)
                        input = ""
                    }
                },
                onInvite = { meal -> viewModel.sendInvitation(meal) }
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
                Text("Loading plans…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items.size, key = { index ->
                    when (val item = items[index]) {
                        is ChatItem.TextItem -> "m-${item.message.id}"
                        is ChatItem.MealItem -> "i-${item.invitation.id}"
                    }
                }) { index ->
                    when (val item = items[index]) {
                        is ChatItem.TextItem -> {
                            val sender = state.profiles[item.message.senderId]
                            val canManage = item.message.senderId == myId && item.message.deletedAt == null
                            MessageBubble(
                                message = item.message,
                                sender = sender,
                                showSender = isGroup,
                                isMine = item.message.senderId == myId,
                                onLongPress = if (canManage) ({ menuMessage = item.message }) else null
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
                                now = now,
                                onRespond = { r -> viewModel.respond(inv.id, r) }
                            )
                        }
                    }
                }
            }
        }
    }

    menuMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { menuMessage = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Message", fontWeight = FontWeight.Black) },
            text = {
                Column {
                    TextButton(
                        onClick = { editTarget = msg; menuMessage = null },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = PickleGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Edit message", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = { deleteTarget = msg; menuMessage = null },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = PickleCoral, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Delete message", color = PickleCoral, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { menuMessage = null }) { Text("Cancel") }
            }
        )
    }

    editTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.body) }
        AlertDialog(
            onDismissRequest = { editTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Edit message", fontWeight = FontWeight.Black) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Message") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (text.isNotBlank()) {
                            viewModel.editMessage(target.id, text)
                            editTarget = null
                        }
                    },
                    enabled = text.isNotBlank() && text != target.body,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PickleGreen)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Delete message?", fontWeight = FontWeight.Black) },
            text = { Text("Everyone will see it as deleted. This can't be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteMessage(target.id)
                        deleteTarget = null
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PickleCoral)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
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
    onLongPress: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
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
        val deleted = message.deletedAt != null
        val bubbleShape = RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 20.dp,
            bottomStart = if (isMine) 20.dp else 6.dp,
            bottomEnd = if (isMine) 6.dp else 20.dp
        )
        val bubbleModifier = Modifier
            .clip(bubbleShape)
            .background(if (isMine) PickleGreen else MaterialTheme.colorScheme.surface)
            .let { base ->
                if (onLongPress != null) {
                    base.combinedClickable(onClick = {}, onLongClick = onLongPress)
                } else base
            }
            .padding(horizontal = 14.dp, vertical = 9.dp)
        Box(modifier = bubbleModifier) {
            Text(
                text = if (deleted) "This message was deleted" else message.body,
                color = when {
                    deleted && isMine -> Color.White.copy(alpha = 0.75f)
                    deleted -> MaterialTheme.colorScheme.onSurfaceVariant
                    isMine -> Color.White
                    else -> MaterialTheme.colorScheme.onSurface
                },
                style = MaterialTheme.typography.bodyLarge,
                fontStyle = if (deleted) androidx.compose.ui.text.font.FontStyle.Italic else null
            )
        }
        val edited = message.editedAt != null && !deleted
        Text(
            text = formatClock(parseTimestamp(message.createdAt)) + if (edited) " · edited" else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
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
    now: Long,
    onRespond: (String) -> Unit
) {
    val expiresAt = parseTimestamp(invitation.expiresAt)
    val expired = expiresAt <= now
    val meal = invitation.mealType.replaceFirstChar { it.uppercase() }
    val gradient = when (invitation.mealType) {
        "breakfast" -> listOf(Color(0xFFF2A900), PickleSun)
        "lunch" -> listOf(PickleCoral, Color(0xFFFFA36C))
        else -> listOf(Color(0xFF7B6BEF), PickleLilac)
    }
    val myResponse = responses.firstOrNull { it.userId == myId }?.response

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
                        text = if (isMine) "You're rallying for $meal!" else "Let's go for ${invitation.mealType}!",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${if (isMine) "You" else senderName} · ${if (expired) "Expired" else formatRemaining(expiresAt, now)}",
                        color = Color.White.copy(alpha = 0.88f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            val options = listOf("going", "maybe", "not_going", "wait_for_me")
            options.chunked(2).forEach { rowOptions ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowOptions.forEach { key ->
                        val selected = myResponse == key
                        val tint = if (selected) PickleInk else Color.White
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) Color.White else Color.White.copy(alpha = 0.18f)
                                )
                                .clickable(enabled = !expired && myId != null) { onRespond(key) }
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
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${responseText(key)} (${people.size}): ${people.joinToString(", ")}",
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
            if (expired) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Cancel,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "This invite expired — start a new one!",
                        color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatInputBar(
    conversationId: String,
    input: String,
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MealChip("Breakfast", mealIcon("breakfast"), enabled = !sendingInvite) { onInvite("breakfast") }
                MealChip("Lunch", mealIcon("lunch"), enabled = !sendingInvite) { onInvite("lunch") }
                MealChip("Dinner", mealIcon("dinner"), enabled = !sendingInvite) { onInvite("dinner") }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    placeholder = { Text("Say something…") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    maxLines = 4
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = onSendMessage,
                    enabled = input.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (input.isNotBlank()) PickleGreen else MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (input.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Groups,
                    contentDescription = null,
                    tint = PickleGreen,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Crew details", fontWeight = FontWeight.Black)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Group name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onRename(name) },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PickleGreen)
                    ) { Text("Save") }
                }
                Spacer(Modifier.height(14.dp))
                Text("Members (${state.members.size})", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                state.members.forEach { member ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PickleAvatar(name = member.displayName, size = 34.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = member.displayName + if (member.id == state.myId) " (you)" else "",
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Medium
                        )
                        if (member.id != state.myId) {
                            TextButton(onClick = { onRemove(member.id) }) {
                                Text("Remove", color = PickleCoral, fontSize = 12.sp)
                            }
                        }
                    }
                }
                if (addable.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Add a friend", fontWeight = FontWeight.Bold)
                    addable.forEach { profile ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PickleAvatar(name = profile.displayName, size = 34.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(profile.displayName, modifier = Modifier.weight(1f))
                            TextButton(onClick = { onAdd(profile.id) }) {
                                Text("Add", color = PickleGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onLeave,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        Icons.Filled.Logout,
                        contentDescription = null,
                        tint = PickleCoral,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Leave group", color = PickleCoral, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
