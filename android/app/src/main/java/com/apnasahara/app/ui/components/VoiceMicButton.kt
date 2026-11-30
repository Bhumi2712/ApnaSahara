package com.apnasahara.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class MicState {
    IDLE,
    LISTENING,
    PROCESSING
}

val Saffron = Color(0xFFFF6B35)
val Orange = Color(0xFFFFA726)
val Teal = Color(0xFF00695C)
val Cream = Color(0xFFFFF8E1)
val EmergencyRed = Color(0xFFD32F2F)
val SuccessGreen = Color(0xFF388E3C)
val ProcessingBlue = Color(0xFF1976D2)

@Composable
fun VoiceMicButton(
    state: MicState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = when (state) {
            MicState.LISTENING -> 1.16f
            MicState.PROCESSING -> 1.06f
            MicState.IDLE -> 1.02f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == MicState.LISTENING) 700 else 1200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = if (state == MicState.LISTENING) 0.7f else 0.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    val backgroundBrush = when (state) {
        MicState.IDLE -> Brush.radialGradient(
            colors = listOf(Orange, Saffron)
        )
        MicState.LISTENING -> Brush.radialGradient(
            colors = listOf(Color(0xFFEF5350), EmergencyRed)
        )
        MicState.PROCESSING -> Brush.radialGradient(
            colors = listOf(Color(0xFF42A5F5), ProcessingBlue)
        )
    }

    val ringColor = when (state) {
        MicState.IDLE -> Orange
        MicState.LISTENING -> EmergencyRed
        MicState.PROCESSING -> ProcessingBlue
    }

    val icon = when (state) {
        MicState.IDLE -> Icons.Filled.Mic
        MicState.LISTENING -> Icons.Filled.Mic
        MicState.PROCESSING -> Icons.Filled.HourglassTop
    }

    val description = when (state) {
        MicState.IDLE -> "Mic button, tap to speak"
        MicState.LISTENING -> "Listening, tap to stop"
        MicState.PROCESSING -> "Processing your voice"
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        if (state == MicState.LISTENING || state == MicState.PROCESSING) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(ringColor.copy(alpha = glowAlpha))
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(120.dp)
                .scale(if (state == MicState.LISTENING) pulseScale else 1f)
                .shadow(
                    elevation = if (state == MicState.LISTENING) 16.dp else 8.dp,
                    shape = CircleShape
                )
                .clip(CircleShape)
                .background(backgroundBrush)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                .semantics {
                    contentDescription = description
                    role = Role.Button
                }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(56.dp)
            )
        }
    }
}
