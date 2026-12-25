package com.pickle.app.ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickle.app.data.Profile
import com.pickle.app.ui.components.OfflineBanner
import com.pickle.app.ui.components.PickleAvatar
import com.pickle.app.ui.components.PickleButton
import com.pickle.app.ui.components.PickleDialog
import com.pickle.app.ui.components.PickleEmptyState
import com.pickle.app.ui.components.PickleField
import com.pickle.app.ui.components.PickleRowDivider
import com.pickle.app.ui.components.PickleSectionTitle
import com.pickle.app.ui.components.mealIcon
import com.pickle.app.ui.components.userColorFor
import com.pickle.app.ui.profile.ProfileScreen
import com.pickle.app.ui.theme.PickleBreakfastEnd
import com.pickle.app.ui.theme.PickleBreakfastStart
import com.pickle.app.ui.theme.PickleCoral
import com.pickle.app.ui.theme.PickleDanger
import com.pickle.app.ui.theme.PickleDinnerEnd
import com.pickle.app.ui.theme.PickleDinnerStart
import com.pickle.app.ui.theme.PickleLunchEnd
import com.pickle.app.ui.theme.PickleLunchStart
import com.pickle.app.ui.theme.PickleOnAccent
import com.pickle.app.ui.theme.PickleTeaEnd
import com.pickle.app.ui.theme.PickleTeaStart
import com.pickle.app.util.formatHomeTime
import com.pickle.app.util.formatRemaining
import com.pickle.app.util.parseTimestamp
import com.pickle.app.util.rememberIsOnline
import com.pickle.app.util.rememberReducedMotion
import kotlinx.coroutines.delay
import java.time.LocalTime

private enum class MainTab(val label: String, val icon: ImageVector) {
    Chats("Chats", Icons.Filled.Forum),
    Meals("Meals", Icons.Filled.Restaurant),
    People("People", Icons.Filled.People),
    Settings("Settings", Icons.Filled.Settings)
}

@Composable
fun HomeScreen(
    onOpenChat: (String) -> Unit,
    onOpenEmailSummaries: () -> Unit,
    onOpenChangePassword: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val onlineUsers by viewModel.onlineUsers.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val reducedMotion = rememberReducedMotion()
    val isOnline = rememberIsOnline()
    var wasOnline by remember { mutableStateOf(isOnline) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var menuTarget by remember { mutableStateOf<ConversationSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<ConversationSummary?>(null) }
    var tab by rememberSaveable { mutableStateOf(MainTab.Chats) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val allUserIds = remember(state.profile?.id, state.friends, state.allUserIds) {
        state.allUserIds.ifEmpty {
            (listOfNotNull(state.profile?.id) + state.friends.map { it.id }).distinct()
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.reload()
        onPauseOrDispose { }
    }

    LaunchedEffect(isOnline) {
        if (isOnline && !wasOnline) viewModel.reload()
        wasOnline = isOnline
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    LaunchedEffect(tab) {
        if (tab == MainTab.Meals) {
            while (true) {
                now = System.currentTimeMillis()
                delay(1000)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            PickleBottomBar(selected = tab, onSelect = { tab = it })
        },
        floatingActionButton = {
            if (tab == MainTab.Chats) {
                Button(
                    onClick = { showNewChatDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New chat", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (tab) {
                MainTab.Chats -> ChatsTab(
                    state = state,
                    allUserIds = allUserIds,
                    onlineUsers = onlineUsers,
                    isOnline = isOnline,
                    reducedMotion = reducedMotion,
                    onOpenChat = onOpenChat,
                    onChatMenu = { menuTarget = it },
                    onStartDirect = { friendId -> viewModel.startDirect(friendId) { onOpenChat(it) } },
                    onOpenSettings = { tab = MainTab.Settings }
                )
                MainTab.Meals -> MealsTab(
                    state = state,
                    now = now,
                    isOnline = isOnline,
                    onOpenChat = onOpenChat
                )
                MainTab.People -> PeopleTab(
                    state = state,
                    allUserIds = allUserIds,
                    onlineUsers = onlineUsers,
                    isOnline = isOnline,
                    onOpenChat = onOpenChat,
                    onStartDirect = { friendId -> viewModel.startDirect(friendId) { onOpenChat(it) } },
                    onNewGroup = { showGroupDialog = true }
                )
                MainTab.Settings -> ProfileScreen(
                    modifier = Modifier.fillMaxSize(),
                    onOpenEmailSummaries = onOpenEmailSummaries,
                    onOpenChangePassword = onOpenChangePassword
                )
            }
        }
    }

    if (showNewChatDialog) {
        NewChatDialog(
            friends = state.friends,
            allUserIds = allUserIds,
            onlineUsers = onlineUsers,
            onDismiss = { showNewChatDialog = false },
            onNewGroup = {
                showNewChatDialog = false
                showGroupDialog = true
            },
            onStartDirect = { friendId ->
                showNewChatDialog = false
                viewModel.startDirect(friendId) { onOpenChat(it) }
            }
        )
    }

    if (showGroupDialog) {
        NewGroupDialog(
            friends = state.friends,
            allUserIds = allUserIds,
            onlineUsers = onlineUsers,
            onDismiss = { showGroupDialog = false },
            onCreate = { name, memberIds ->
                viewModel.createGroup(name, memberIds) { id ->
                    showGroupDialog = false
                    onOpenChat(id)
                }
            }
        )
    }

    menuTarget?.let { target ->
        PickleDialog(
            onDismiss = { menuTarget = null },
            title = target.title,
            icon = if (target.muted) Icons.Filled.NotificationsOff else Icons.Filled.Notifications,
            dismissText = "Cancel"
        ) {
            Column {
                ChatMenuAction(
                    label = if (target.muted) "Unmute notifications" else "Mute notifications",
                    icon = if (target.muted) Icons.Filled.Notifications else Icons.Filled.NotificationsOff
                ) {
                    menuTarget = null
                    viewModel.setConversationMuted(target.conversation.id, !target.muted)
                }
                ChatMenuAction(
                    label = "Delete chat",
                    icon = Icons.Filled.Delete,
                    color = PickleDanger
                ) {
                    menuTarget = null
                    deleteTarget = target
                }
            }
        }
    }

    deleteTarget?.let { target ->
        PickleDialog(
            onDismiss = { deleteTarget = null },
            title = "Delete chat?",
            icon = Icons.Filled.Delete,
            iconTint = PickleDanger,
            confirmText = "Delete",
            confirmColor = PickleDanger,
            onConfirm = {
                deleteTarget = null
                viewModel.hideConversation(target.conversation.id)
            },
            dismissText = "Cancel"
        ) {
            Text(
                text = if (target.isGroup) {
                    "\"${target.title}\" will be removed from your chats. New messages will bring it back."
                } else {
                    "This chat with ${target.title} will be removed from your home screen. New messages will bring it back."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun PickleBottomBar(
    selected: MainTab,
    onSelect: (MainTab) -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            PickleRowDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                MainTab.entries.forEach { item ->
                    val active = item == selected
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .selectable(
                                selected = active,
                                onClick = { onSelect(item) }
                            )
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Normal,
                            color = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatsTab(
    state: HomeUiState,
    allUserIds: List<String>,
    onlineUsers: Set<String>,
    isOnline: Boolean,
    reducedMotion: Boolean,
    onOpenChat: (String) -> Unit,
    onChatMenu: (ConversationSummary) -> Unit,
    onStartDirect: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val groups = state.summaries.filter { it.isGroup }
    val directs = state.summaries.filterNot { it.isGroup }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp)
    ) {
        if (!isOnline) {
            item {
                OfflineBanner(
                    text = "You're offline. Showing your last loaded chats.",
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .padding(bottom = 14.dp)
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greetingForNow(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Hey ${state.profile?.displayName?.substringBefore(" ") ?: "there"} 👋",
                        style = MaterialTheme.typography.headlineMedium,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                PickleAvatar(
                    name = state.profile?.displayName ?: "?",
                    size = 46.dp,
                    online = isOnline,
                    color = userColorFor(state.profile?.id ?: "", allUserIds),
                    avatar = state.profile?.avatar,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onOpenSettings() }
                )
            }
        }

        if (state.friends.isNotEmpty()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(bottom = 18.dp)
                ) {
                    items(state.friends, key = { it.id }) { friend ->
                        FriendBubble(
                            friend = friend,
                            color = userColorFor(friend.id, allUserIds),
                            online = friend.id in onlineUsers,
                            modifier = Modifier,
                            onClick = { onStartDirect(friend.id) }
                        )
                    }
                }
            }
        }

        if (state.loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
        }

        if (!state.loading && state.summaries.isEmpty()) {
            item {
                PickleEmptyState(
                    icon = if (isOnline) Icons.Filled.Forum else Icons.Filled.WifiOff,
                    title = if (isOnline) "Nothing planned yet" else "You're offline",
                    subtitle = if (isOnline) "Tap + New chat to start a group, or tap a friend above to say hi."
                    else "Reconnect to load your chats and plans.",
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        if (groups.isNotEmpty()) {
            item {
                PickleSectionTitle(
                    text = "Groups",
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                )
            }
            items(groups, key = { it.conversation.id }) { summary ->
                ConversationRow(
                    summary = summary,
                    color = null,
                    online = false,
                    modifier = Modifier,
                    onClick = { onOpenChat(summary.conversation.id) },
                    onLongClick = { onChatMenu(summary) }
                )
            }
        }

        if (directs.isNotEmpty()) {
            item {
                PickleSectionTitle(
                    text = "Direct",
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                )
            }
            items(directs, key = { it.conversation.id }) { summary ->
                ConversationRow(
                    summary = summary,
                    color = summary.otherUserId?.let { userColorFor(it, allUserIds) },
                    online = summary.otherUserId != null && summary.otherUserId in onlineUsers,
                    modifier = Modifier,
                    onClick = { onOpenChat(summary.conversation.id) },
                    onLongClick = { onChatMenu(summary) }
                )
            }
        }
    }
}

private fun greetingForNow(): String {
    val hour = LocalTime.now().hour
    return when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
}

@Composable
private fun FriendBubble(
    friend: Profile,
    color: Color,
    online: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(2.dp)
    ) {
        PickleAvatar(
            name = friend.displayName,
            size = 46.dp,
            online = online,
            color = color,
            avatar = friend.avatar
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = friend.displayName.substringBefore(" "),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    summary: ConversationSummary,
    color: Color? = null,
    online: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PickleAvatar(
            name = summary.title,
            size = 46.dp,
            isGroup = summary.isGroup,
            color = color,
            online = !summary.isGroup && online,
            avatar = summary.otherAvatar
        )
        Spacer(Modifier.width(12.dp))
        val unread = summary.unreadCount > 0
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = summary.title,
                    fontWeight = if (unread) FontWeight.ExtraBold else FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = if (unread) MaterialTheme.colorScheme.onBackground
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (summary.muted) {
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Filled.NotificationsOff,
                        contentDescription = "Muted",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = summary.preview,
                fontSize = 13.sp,
                fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                color = if (unread) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatHomeTime(summary.lastTimestamp),
                fontSize = 12.sp,
                fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                color = if (unread) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (summary.unreadCount > 0) {
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(PickleCoral)
                        .padding(horizontal = 8.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (summary.unreadCount > 99) "99+" else "${summary.unreadCount}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PickleOnAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMenuAction(
    label: String,
    icon: ImageVector,
    color: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text = label, color = color, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
private fun MealsTab(
    state: HomeUiState,
    now: Long,
    isOnline: Boolean,
    onOpenChat: (String) -> Unit
) {
    val activeMeals = state.meals.filter { parseTimestamp(it.invitation.expiresAt) > now }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isOnline) {
            item {
                OfflineBanner(
                    text = "You're offline. Meal plans may be out of date.",
                    modifier = Modifier.clip(RoundedCornerShape(16.dp))
                )
            }
        }
        item {
            Column(modifier = Modifier.padding(bottom = 2.dp)) {
                Text(
                    text = "Meals",
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "What's cooking with your crew",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (activeMeals.isEmpty()) {
            item {
                PickleEmptyState(
                    icon = Icons.Filled.Restaurant,
                    title = "No active meal plans",
                    subtitle = "Open a chat and tap + to invite the crew for tea, breakfast, lunch or dinner."
                )
            }
        } else {
            items(activeMeals, key = { it.invitation.id }) { plan ->
                MealPlanCard(plan = plan, now = now, onClick = {
                    onOpenChat(plan.invitation.conversationId)
                })
            }
        }
    }
}

@Composable
private fun MealPlanCard(plan: MealPlan, now: Long, onClick: () -> Unit) {
    val invitation = plan.invitation
    val gradient = when (invitation.mealType) {
        "breakfast" -> listOf(PickleBreakfastStart, PickleBreakfastEnd)
        "lunch" -> listOf(PickleLunchStart, PickleLunchEnd)
        "tea" -> listOf(PickleTeaStart, PickleTeaEnd)
        else -> listOf(PickleDinnerStart, PickleDinnerEnd)
    }
    val meal = invitation.mealType.replaceFirstChar { it.uppercase() }
    val going = plan.responses.count { it.response == "going" }
    val maybe = plan.responses.count { it.response == "maybe" }
    val wait = plan.responses.count { it.response == "wait_for_me" }
    val summary = buildList {
        if (going > 0) add("$going going")
        if (maybe > 0) add("$maybe maybe")
        if (wait > 0) add("$wait waiting")
    }.joinToString(" · ").ifBlank { "No replies yet" }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(gradient))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = mealIcon(invitation.mealType),
                    contentDescription = null,
                    tint = PickleOnAccent,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$meal · ${plan.conversationTitle}",
                        color = PickleOnAccent,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${plan.senderName} · ${formatRemaining(parseTimestamp(invitation.expiresAt), now)}",
                        color = PickleOnAccent.copy(alpha = 0.94f),
                        fontSize = 13.sp
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = summary,
                color = PickleOnAccent.copy(alpha = 0.9f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PeopleTab(
    state: HomeUiState,
    allUserIds: List<String>,
    onlineUsers: Set<String>,
    isOnline: Boolean,
    onOpenChat: (String) -> Unit,
    onStartDirect: (String) -> Unit,
    onNewGroup: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp)
    ) {
        if (!isOnline) {
            item {
                OfflineBanner(
                    text = "You're offline. People list may be out of date.",
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .padding(bottom = 14.dp)
                )
            }
        }
        item {
            Column(modifier = Modifier.padding(bottom = 14.dp)) {
                Text(
                    text = "People",
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${state.friends.size + 1} of 5 in the crew. Tap a face to say hi.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PickleAvatar(
                    name = state.profile?.displayName ?: "?",
                    size = 46.dp,
                    online = isOnline,
                    color = userColorFor(state.profile?.id ?: "", allUserIds),
                    avatar = state.profile?.avatar
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.profile?.displayName ?: "You",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "@${state.profile?.username ?: ""}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "You",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { PickleRowDivider() }
        item {
            PickleSectionTitle(
                text = "Crew",
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
            )
        }
        if (state.friends.isEmpty()) {
            item {
                Text(
                    text = "No one else has joined yet. Share the invite code below.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
        } else {
            items(state.friends, key = { it.id }) { friend ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onStartDirect(friend.id) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PickleAvatar(
                        name = friend.displayName,
                        size = 44.dp,
                        online = friend.id in onlineUsers,
                        color = userColorFor(friend.id, allUserIds),
                        avatar = friend.avatar
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = friend.displayName,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "@${friend.username}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "Message ${friend.displayName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        item {
            Spacer(Modifier.height(10.dp))
            PickleRowDivider()
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Invite code",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "PICKLE2026",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "Send this to your friends so they can join.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Spacer(Modifier.height(18.dp))
            PickleButton(
                text = "New group",
                onClick = onNewGroup
            )
        }
    }
}

@Composable
private fun NewChatDialog(
    friends: List<Profile>,
    allUserIds: List<String>,
    onlineUsers: Set<String>,
    onDismiss: () -> Unit,
    onNewGroup: () -> Unit,
    onStartDirect: (String) -> Unit
) {
    PickleDialog(
        onDismiss = onDismiss,
        title = "New chat",
        icon = Icons.Filled.Add,
        dismissText = "Cancel"
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onNewGroup)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text("New group", fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (friends.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            PickleSectionTitle("Message someone")
            Spacer(Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                friends.forEach { friend ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onStartDirect(friend.id) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PickleAvatar(
                            name = friend.displayName,
                            size = 36.dp,
                            online = friend.id in onlineUsers,
                            color = userColorFor(friend.id, allUserIds),
                            avatar = friend.avatar
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(friend.displayName, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun NewGroupDialog(
    friends: List<Profile>,
    allUserIds: List<String>,
    onlineUsers: Set<String>,
    onDismiss: () -> Unit,
    onCreate: (String, List<String>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    val selected = remember { mutableStateOf(setOf<String>()) }
    PickleDialog(
        onDismiss = onDismiss,
        title = "New group",
        icon = Icons.Filled.Groups,
        confirmText = "Create group",
        onConfirm = { onCreate(name, selected.value.toList()) },
        confirmEnabled = name.isNotBlank(),
        dismissText = "Cancel"
    ) {
        PickleField(
            label = "Group name",
            value = name,
            onValueChange = { name = it },
            placeholder = "The Jar",
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Who's coming?",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp
        )
        Spacer(Modifier.height(4.dp))
        if (friends.isEmpty()) {
            Text(
                text = "No one else has joined yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(
                modifier = Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                friends.forEach { friend ->
                    val checked = friend.id in selected.value
                    val toggle = {
                        selected.value = if (checked) selected.value - friend.id
                        else selected.value + friend.id
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { toggle() }
                            .padding(vertical = 2.dp)
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { toggle() })
                        PickleAvatar(
                            name = friend.displayName,
                            size = 34.dp,
                            online = friend.id in onlineUsers,
                            color = userColorFor(friend.id, allUserIds),
                            avatar = friend.avatar
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(friend.displayName, fontWeight = FontWeight.SemiBold)
                        if (checked) {
                            Spacer(Modifier.weight(1f))
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
