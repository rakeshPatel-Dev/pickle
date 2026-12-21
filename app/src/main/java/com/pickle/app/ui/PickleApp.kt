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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pickle.app.R
import com.pickle.app.notifications.PickleRealtimeService
import com.pickle.app.ui.auth.AuthScreen
import com.pickle.app.ui.chat.ChatScreen
import com.pickle.app.ui.home.HomeScreen
import com.pickle.app.ui.profile.ProfileScreen
import com.pickle.app.ui.theme.PickleGreen
import com.pickle.app.ui.theme.PickleGreenLight
import com.pickle.app.util.rememberReducedMotion
import io.github.jan.supabase.auth.status.SessionStatus

@Composable
fun PickleApp(
    openConversationId: String?,
    onOpenHandled: () -> Unit,
    rootViewModel: RootViewModel = hiltViewModel()
) {
    val status by rootViewModel.sessionStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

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
            }
            else -> Unit
        }
    }

    when (status) {
        is SessionStatus.Initializing -> Splash()
        is SessionStatus.NotAuthenticated -> AuthScreen()
        is SessionStatus.Authenticated -> {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = "home") {
                composable("home") {
                    HomeScreen(
                        onOpenChat = { id -> navController.navigate("chat/$id") },
                        onOpenProfile = { navController.navigate("profile") }
                    )
                }
                composable(
                    route = "chat/{conversationId}",
                    arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                ) {
                    ChatScreen(onBack = { navController.popBackStack() })
                }
                composable("profile") {
                    ProfileScreen(onBack = { navController.popBackStack() })
                }
            }
            LaunchedEffect(openConversationId) {
                if (!openConversationId.isNullOrBlank()) {
                    navController.navigate("chat/$openConversationId")
                    onOpenHandled()
                }
            }
        }
        else -> Splash()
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
            .background(Brush.verticalGradient(listOf(PickleGreen, PickleGreenLight))),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.pickle_logo),
            contentDescription = "Pickle logo",
            modifier = Modifier
                .size(86.dp)
                .graphicsLayer {
                    scaleX = logoScale
                    scaleY = logoScale
                }
                .clip(RoundedCornerShape(26.dp))
        )
        Text(
            text = "Pickle",
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Black,
            style = MaterialTheme.typography.headlineMedium
        )
    }
}
