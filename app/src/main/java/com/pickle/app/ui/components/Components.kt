package com.pickle.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickle.app.ui.theme.PickleCoral
import com.pickle.app.ui.theme.PickleLilac
import com.pickle.app.ui.theme.PickleSky
import com.pickle.app.ui.theme.PickleSun

private val avatarPalette = listOf(
    PickleSun,
    PickleCoral,
    PickleLilac,
    PickleSky,
    Color(0xFF7BD389),
    Color(0xFFFFA45B)
)

fun avatarColorFor(seed: String): Color =
    avatarPalette[(seed.hashCode().let { if (it < 0) -it else it }) % avatarPalette.size]

@Composable
fun PickleAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    emoji: String? = null
) {
    val color = avatarColorFor(name)
    Box(
        modifier = modifier
            .size(size)
            .background(
                brush = Brush.linearGradient(
                    listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.65f))
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = emoji ?: name.trim().take(1).uppercase().ifEmpty { "?" },
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * 0.42f).sp
        )
    }
}
