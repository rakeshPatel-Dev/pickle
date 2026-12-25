package com.pickle.app.ui.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pickle.app.BuildConfig
import com.pickle.app.R
import com.pickle.app.ui.components.AVATAR_KEYS
import com.pickle.app.ui.components.OfflineBanner
import com.pickle.app.ui.components.PickleAvatar
import com.pickle.app.ui.components.PickleButton
import com.pickle.app.ui.components.PickleDangerAction
import com.pickle.app.ui.components.PickleDialog
import com.pickle.app.ui.components.PickleField
import com.pickle.app.ui.components.PickleRowDivider
import com.pickle.app.ui.components.PickleSectionTitle
import com.pickle.app.ui.components.PickleSegmented
import com.pickle.app.ui.components.PickleToggle
import com.pickle.app.ui.components.userColorFor
import com.pickle.app.ui.theme.PickleDanger
import com.pickle.app.util.AppPreferences
import com.pickle.app.util.rememberIsOnline

@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    onOpenEmailSummaries: () -> Unit = {},
    onOpenChangePassword: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val isOnline = rememberIsOnline()
    val themeMode by AppPreferences.themeMode.collectAsState()
    val notifyMessages by AppPreferences.notifyMessages.collectAsState()
    val notifyPlans by AppPreferences.notifyPlans.collectAsState()
    var name by remember(state.profile?.id) { mutableStateOf(state.profile?.displayName ?: "") }
    var showAvatarPicker by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.profile?.displayName) {
        state.profile?.displayName?.let { name = it }
    }

    val themeKeys = listOf("system", "light", "dark")
    val themeIndex = themeKeys.indexOf(themeMode).coerceAtLeast(0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp, bottom = 28.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(16.dp))

        if (!isOnline) {
            OfflineBanner(
                text = "You're offline. Profile edits will sync when you reconnect.",
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .padding(bottom = 14.dp)
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val allUserIds = (state.allProfiles.map { it.id } + listOfNotNull(state.profile?.id)).distinct()
            PickleAvatar(
                name = state.profile?.displayName ?: "?",
                size = 76.dp,
                online = isOnline,
                color = userColorFor(state.profile?.id ?: "", allUserIds),
                avatar = state.profile?.avatar,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { showAvatarPicker = true }
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = state.profile?.displayName ?: "",
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "@${state.profile?.username ?: ""}",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tap avatar to change",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showAvatarPicker = true }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        Spacer(Modifier.height(22.dp))
        PickleSectionTitle("Profile")
        Spacer(Modifier.height(8.dp))
        PickleField(
            label = "Display name",
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth()
        )
        if (state.savedMessage != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.savedMessage ?: "",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        if (state.error != null) {
            Spacer(Modifier.height(8.dp))
            Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(10.dp))
        PickleButton(
            text = "Save name",
            onClick = { viewModel.updateDisplayName(name) },
            enabled = isOnline,
            loading = state.saving,
            loadingText = "Saving…"
        )

        Spacer(Modifier.height(22.dp))
        PickleRowDivider()
        Spacer(Modifier.height(18.dp))
        PickleSectionTitle("Appearance")
        Spacer(Modifier.height(8.dp))
        PickleSegmented(
            options = listOf("System", "Light", "Dark"),
            selectedIndex = themeIndex,
            onSelect = { AppPreferences.setThemeMode(themeKeys[it]) }
        )

        Spacer(Modifier.height(22.dp))
        PickleRowDivider()
        Spacer(Modifier.height(18.dp))
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .clickable { onOpenEmailSummaries() }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.mailbot_avatar),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(15.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Email summaries",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Mail Bot Gmail digests",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        PickleRowDivider()
        Spacer(Modifier.height(18.dp))
        PickleSectionTitle("Notifications")
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Messages", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            PickleToggle(
                checked = notifyMessages,
                onCheckedChange = { AppPreferences.setNotifyMessages(it) }
            )
        }
        PickleRowDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Meal & tea plans",
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
            PickleToggle(
                checked = notifyPlans,
                onCheckedChange = { AppPreferences.setNotifyPlans(it) }
            )
        }
        PickleRowDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Invite code", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(
                "PICKLE2026",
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

        Spacer(Modifier.height(22.dp))
        PickleRowDivider()
        Spacer(Modifier.height(18.dp))
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .clickable { onOpenChangePassword() }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Change password",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Update your Pickle password",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        PickleRowDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Version", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(
                text = "Pickle ${BuildConfig.VERSION_NAME}",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        PickleRowDivider()
        Spacer(Modifier.height(8.dp))
        PickleDangerAction(
            text = "Log out",
            icon = Icons.AutoMirrored.Filled.Logout,
            onClick = { showLogoutConfirm = true }
        )
    }

    if (showAvatarPicker) {
        val allUserIds = (state.allProfiles.map { it.id } + listOfNotNull(state.profile?.id)).distinct()
        PickleDialog(
            onDismiss = { showAvatarPicker = false },
            title = "Choose avatar",
            dismissText = "Cancel"
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                (listOf<String?>(null) + AVATAR_KEYS).chunked(3).forEach { rowKeys ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rowKeys.forEach { key ->
                            val selected = state.profile?.avatar == key
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .then(
                                        if (selected) Modifier.border(
                                            2.dp,
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(20.dp)
                                        ) else Modifier
                                    )
                                    .clickable {
                                        showAvatarPicker = false
                                        viewModel.updateAvatar(key)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                PickleAvatar(
                                    name = state.profile?.displayName ?: "?",
                                    size = 52.dp,
                                    color = userColorFor(state.profile?.id ?: "", allUserIds),
                                    avatar = key
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Pick an illustrated avatar, or keep your initials.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showLogoutConfirm) {
        PickleDialog(
            onDismiss = { showLogoutConfirm = false },
            title = "Log out?",
            icon = Icons.AutoMirrored.Filled.Logout,
            iconTint = PickleDanger,
            confirmText = "Log out",
            confirmColor = PickleDanger,
            onConfirm = {
                showLogoutConfirm = false
                viewModel.logout()
            },
            dismissText = "Cancel"
        ) {
            Text(
                text = "You'll need to log back in to see your chats and plans.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
