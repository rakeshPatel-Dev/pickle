package com.pickle.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pickle.app.BuildConfig
import com.pickle.app.R
import com.pickle.app.notifications.NotificationHelper
import com.pickle.app.notifications.PickleRealtimeService
import com.pickle.app.ui.auth.AuthScreen
import com.pickle.app.ui.chat.ChatScreen
import com.pickle.app.ui.components.PickleDialog
import com.pickle.app.ui.gmail.GmailBotScreen
import com.pickle.app.ui.home.HomeScreen
import com.pickle.app.ui.profile.ChangePasswordScreen
import com.pickle.app.ui.theme.PickleGreen
import com.pickle.app.ui.theme.PickleOnAccent
import com.pickle.app.util.AppUpdater
import com.pickle.app.util.rememberReducedMotion
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun PickleApp(
    openConversationId: String?,
    onOpenHandled: () -> Unit,
    rootViewModel: RootViewModel = hiltViewModel()
) {
    val status by rootViewModel.sessionStatus.collectAsStateWithLifecycle()
    val startupReady by rootViewModel.startupReady.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    var updateInfo by remember { mutableStateOf<AppUpdater.ReleaseInfo?>(null) }
    var showUpdate by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var awaitingInstallPermission by remember { mutableStateOf(false) }

    LifecycleResumeEffect(status) {
        if (awaitingInstallPermission) {
            awaitingInstallPermission = false
            val apk = downloadedApk
            if (apk != null && AppUpdater.canInstall(context)) {
                runCatching { AppUpdater.install(context, apk) }
                    .onSuccess { showUpdate = false }
                    .onFailure { updateError = "Could not open the installer." }
            } else {
                updateError = "Allow Pickle to install updates, then tap Update again."
            }
        }
        if (status is SessionStatus.Authenticated && updateInfo == null) {
            scope.launch {
                runCatching { AppUpdater.checkForUpdate() }.getOrNull()?.let { info ->
                    updateInfo = info
                    updateError = null
                    showUpdate = true
                }
            }
        }
        onPauseOrDispose { }
    }

    LaunchedEffect(status) {
        when (status) {
            is SessionStatus.Authenticated -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                runCatching {
                    ContextCompat.startForegroundService(
                        context,
                        Intent(context, PickleRealtimeService::class.java)
                    )
                }
            }
            is SessionStatus.NotAuthenticated -> {
                runCatching { context.stopService(Intent(context, PickleRealtimeService::class.java)) }
                rootViewModel.clearCachedSession()
            }
            else -> Unit
        }
    }

    val optimisticCache = rootViewModel.startupUserId != null &&
        (status is SessionStatus.Authenticated || status is SessionStatus.Initializing)
    val showApp = status is SessionStatus.Authenticated ||
        (status is SessionStatus.Initializing && rootViewModel.startupUserId != null)
    when {
        optimisticCache && !startupReady -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
        }
        showApp -> {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = "home") {
                composable("home") {
                    HomeScreen(
                        onOpenChat = { id -> navController.navigate("chat/$id") },
                        onOpenEmailSummaries = { navController.navigate("gmail") },
                        onOpenChangePassword = { navController.navigate("password") }
                    )
                }
                composable("gmail") {
                    GmailBotScreen(onBack = { navController.popBackStack() })
                }
                composable("password") {
                    ChangePasswordScreen(onBack = { navController.popBackStack() })
                }
                composable(
                    route = "chat/{conversationId}",
                    arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                ) {
                    ChatScreen(onBack = { navController.popBackStack() })
                }
            }
            LaunchedEffect(openConversationId) {
                if (!openConversationId.isNullOrBlank()) {
                    NotificationHelper.clearConversation(context, openConversationId)
                    navController.navigate("chat/$openConversationId")
                    onOpenHandled()
                }
            }
        }
        status is SessionStatus.NotAuthenticated -> AuthScreen()
        else -> Splash()
    }

    val info = updateInfo
    if (showUpdate && info != null) {
        PickleDialog(
            onDismiss = { if (!downloading) showUpdate = false },
            title = "Update available",
            icon = Icons.Filled.SystemUpdate,
            confirmText = if (downloading) "Downloading…" else "Update",
            onConfirm = {
                if (!downloading) {
                    updateError = null
                    downloading = true
                    scope.launch {
                        runCatching { AppUpdater.downloadApk(context, info.apkUrl) }
                            .onSuccess { apk ->
                                downloading = false
                                downloadedApk = apk
                                if (AppUpdater.canInstall(context)) {
                                    runCatching { AppUpdater.install(context, apk) }
                                        .onSuccess { showUpdate = false }
                                        .onFailure { updateError = "Could not open the installer." }
                                } else {
                                    awaitingInstallPermission = true
                                    runCatching { AppUpdater.openInstallPermission(context) }
                                        .onFailure {
                                            awaitingInstallPermission = false
                                            updateError = "Could not open install permission settings."
                                        }
                                }
                            }
                            .onFailure {
                                downloading = false
                                updateError = "Could not download the update. Check your connection and try again."
                            }
                    }
                }
            },
            confirmEnabled = !downloading,
            dismissText = if (downloading) null else "Later",
            onDismissAction = { showUpdate = false }
        ) {
            Column {
                Text("Pickle ${info.version} is ready. You have ${BuildConfig.VERSION_NAME}.")
                if (downloading) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Downloading the new version…")
                    }
                }
                if (updateError != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = updateError ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun Splash() {
    val reducedMotion = rememberReducedMotion()
    val logoScale = if (reducedMotion) 1f else {
        val transition = rememberInfiniteTransition(label = "splash_pulse")
        val scale by transition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scale"
        )
        scale
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .graphicsLayer {
                    rotationZ = -6f
                    scaleX = logoScale
                    scaleY = logoScale
                }
                .clip(RoundedCornerShape(24.dp))
                .background(PickleOnAccent),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.pickle_logo),
                contentDescription = "Pickle logo",
                modifier = Modifier.size(60.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Pickle",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.headlineMedium
        )
    }
}
