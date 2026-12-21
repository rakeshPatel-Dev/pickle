package com.pickle.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FreeBreakfast
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.ThumbUpAlt
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pickle.app.ui.theme.PickleSun

private val avatarPalette = listOf(
    Color(0xFFA85F00),
    Color(0xFFB23A2E),
    Color(0xFF5A45B5),
    Color(0xFF236B88),
    Color(0xFF3E7A2B),
    Color(0xFFA64B12)
)

fun mealIcon(mealType: String): ImageVector = when (mealType) {
    "breakfast" -> Icons.Filled.FreeBreakfast
    "lunch" -> Icons.Filled.LunchDining
    "tea" -> Icons.Filled.LocalCafe
    else -> Icons.Filled.DinnerDining
}

fun responseIcon(response: String): ImageVector = when (response) {
    "going" -> Icons.Filled.ThumbUpAlt
    "maybe" -> Icons.Filled.HelpOutline
    "not_going" -> Icons.Filled.Cancel
    else -> Icons.Filled.DirectionsRun
}

fun responseText(response: String, short: Boolean = false): String = when (response) {
    "going" -> "Going"
    "maybe" -> "Maybe"
    "not_going" -> "Not going"
    else -> if (short) "Wait for me" else "Wait for me"
}

fun avatarColorFor(seed: String): Color =
    avatarPalette[(seed.hashCode().let { if (it < 0) -it else it }) % avatarPalette.size]

@Composable
fun OfflineBanner(
    text: String = "You're offline. Check your connection.",
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PickleSun.copy(alpha = 0.28f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.WifiOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun PickleAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    icon: ImageVector? = null
) {
    val color = avatarColorFor(name)
    Box(
        modifier = modifier
            .size(size)
            .background(
                brush = Brush.linearGradient(
                    listOf(color, color.copy(alpha = 0.82f))
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.52f)
            )
        } else {
            Text(
                text = name.trim().take(1).uppercase().ifEmpty { "?" },
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.42f).sp
            )
        }
    }
}

/**
 * One consistent dialog shell: header with icon + title, body, then a separated action row.
 */
@Composable
fun PickleDialog(
    onDismiss: () -> Unit,
    title: String,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    confirmColor: Color = MaterialTheme.colorScheme.primary,
    dismissText: String? = "Cancel",
    onDismissAction: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shadowElevation = 14.dp
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(iconTint.copy(alpha = 0.14f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    content()
                    if (confirmText != null || dismissText != null) {
                        Spacer(Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (dismissText != null) {
                                TextButton(onClick = onDismissAction ?: onDismiss) {
                                    Text(
                                        text = dismissText,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (confirmText != null && onConfirm != null) {
                                Spacer(Modifier.width(8.dp))
                                val confirmContent = when (confirmColor) {
                                    MaterialTheme.colorScheme.primary -> MaterialTheme.colorScheme.onPrimary
                                    MaterialTheme.colorScheme.error -> MaterialTheme.colorScheme.onError
                                    else -> Color.White
                                }
                                Button(
                                    onClick = onConfirm,
                                    enabled = confirmEnabled,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = confirmColor,
                                        contentColor = confirmContent
                                    )
                                ) {
                                    Text(confirmText, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
