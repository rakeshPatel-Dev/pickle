package com.pickle.app.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pickle.app.R
import com.pickle.app.ui.components.OfflineBanner
import com.pickle.app.ui.components.PickleButton
import com.pickle.app.ui.components.PickleField
import com.pickle.app.ui.components.PickleSegmented
import com.pickle.app.ui.theme.PickleOnAccent
import com.pickle.app.util.rememberIsOnline

@Composable
fun AuthScreen(viewModel: AuthViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    var username by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var inviteCode by rememberSaveable { mutableStateOf("") }
    val isOnline = rememberIsOnline()
    val joining = state.isRegister

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 22.dp)
    ) {
        if (!isOnline) {
            OfflineBanner(
                text = "You're offline. Connect to log in or join.",
                modifier = Modifier.clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.height(14.dp))
        }

        val logoShape = RoundedCornerShape(18.dp)
        Column(
            modifier = Modifier
                .size(56.dp)
                .graphicsLayer { rotationZ = -6f }
                .clip(logoShape)
                .background(PickleOnAccent)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), logoShape),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.pickle_logo),
                contentDescription = "Pickle logo",
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = if (joining) "Join the jar" else "Welcome back",
            style = MaterialTheme.typography.headlineMedium,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (joining) "You need an invite code to get in." else "Your people are waiting.",
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))

        PickleSegmented(
            options = listOf("Log in", "Join"),
            selectedIndex = if (joining) 1 else 0,
            onSelect = { index ->
                val shouldBeRegister = index == 1
                if (shouldBeRegister != state.isRegister) viewModel.toggleMode()
            }
        )
        Spacer(Modifier.height(18.dp))

        PickleField(
            label = "Username",
            value = username,
            onValueChange = { username = it.filter { c -> c.isLetterOrDigit() || c == '_' }.lowercase() },
            placeholder = if (joining) "pick a username" else "maya_k",
            modifier = Modifier.fillMaxWidth()
        )
        if (joining) {
            Spacer(Modifier.height(12.dp))
            PickleField(
                label = "Display name",
                value = displayName,
                onValueChange = { displayName = it },
                placeholder = "Maya",
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))
        PickleField(
            label = "Password",
            value = password,
            onValueChange = { password = it },
            placeholder = "••••••••",
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        if (joining) {
            Spacer(Modifier.height(12.dp))
            PickleField(
                label = "Invite code",
                value = inviteCode,
                onValueChange = { inviteCode = it },
                placeholder = "PKL-7X2Q",
                dashed = true,
                letterSpacing = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (state.error != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = state.error ?: "",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(Modifier.height(20.dp))
        PickleButton(
            text = if (joining) "Join Pickle" else "Log in",
            onClick = {
                if (joining) {
                    viewModel.register(username, displayName, password, inviteCode)
                } else {
                    viewModel.login(username, password)
                }
            },
            enabled = isOnline,
            loading = state.loading,
            loadingText = if (joining) "Joining…" else "Logging in…"
        )

        Spacer(Modifier.height(18.dp))
        Text(
            text = "For you and 4 friends",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}
