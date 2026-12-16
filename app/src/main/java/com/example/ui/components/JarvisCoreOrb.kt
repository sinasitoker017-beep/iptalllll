package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.JarvisCoreState
import com.example.ui.theme.JarvisAzure
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisError
import com.example.ui.theme.JarvisSuccess
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTurquoise
import com.example.ui.theme.JarvisWarning

@Composable
fun JarvisCoreOrb(
    state: JarvisCoreState,
    audioLevel: Float,
    onOrbClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 188.dp
) {
    val primaryColor by animateColorAsState(
        targetValue = when (state) {
            JarvisCoreState.IDLE -> JarvisCyan
            JarvisCoreState.LISTENING -> JarvisTurquoise
            JarvisCoreState.THINKING -> JarvisAzure
            JarvisCoreState.EXECUTING -> JarvisSuccess
            JarvisCoreState.SPEAKING -> JarvisCyan
            JarvisCoreState.AWAITING_CONFIRMATION -> JarvisWarning
            JarvisCoreState.OFFLINE_READY -> JarvisTextMuted
            JarvisCoreState.ERROR -> JarvisError
        },
        animationSpec = tween(350),
        label = "orbPrimaryColor"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (state) {
            JarvisCoreState.LISTENING -> JarvisCyan
            JarvisCoreState.THINKING -> JarvisTurquoise
            JarvisCoreState.AWAITING_CONFIRMATION -> JarvisCyan
            JarvisCoreState.ERROR -> JarvisWarning
            else -> JarvisAzure
        },
        animationSpec = tween(350),
        label = "orbSecondaryColor"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "jarvisCore")

    val slowRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == JarvisCoreState.THINKING) 2200 else 10000,
                easing = LinearEasing
            )
        ),
        label = "slowRotation"
    )

    val reverseRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == JarvisCoreState.THINKING || state == JarvisCoreState.EXECUTING) 1800 else 14000,
                easing = LinearEasing
            )
        ),
        label = "reverseRotation"
    )

    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == JarvisCoreState.SPEAKING) 550 else 2200,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathingScale"
    )

    val smoothAudio by animateFloatAsState(
        targetValue = if (state == JarvisCoreState.LISTENING) audioLevel else 0f,
        animationSpec = spring(stiffness = 380f),
        label = "smoothAudio"
    )

    val stateLabel = when (state) {
        JarvisCoreState.IDLE -> stringResource(R.string.state_idle)
        JarvisCoreState.LISTENING -> stringResource(R.string.state_listening)
        JarvisCoreState.THINKING -> stringResource(R.string.state_thinking)
        JarvisCoreState.EXECUTING -> stringResource(R.string.state_executing)
        JarvisCoreState.SPEAKING -> stringResource(R.string.state_speaking)
        JarvisCoreState.AWAITING_CONFIRMATION -> stringResource(R.string.state_confirm)
        JarvisCoreState.OFFLINE_READY -> stringResource(R.string.state_offline)
        JarvisCoreState.ERROR -> stringResource(R.string.state_error)
    }

    val interactionSource = remember { MutableInteractionSource() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(orbSize)
                .clip(CircleShape)
                .testTag("jarvis_core_orb")
                .semantics {
                    contentDescription = "JARVIS Çekirdeği: $stateLabel. Dinlemek için dokunun."
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = primaryColor),
                    role = Role.Button,
                    onClick = onOrbClick
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = (size.minDimension / 2f) * 0.92f
                val reactivePulse = 1f + (smoothAudio * 0.14f)

                // Ambient outer glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.28f),
                            secondaryColor.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxRadius * breathingScale * reactivePulse
                    ),
                    radius = maxRadius * breathingScale * reactivePulse,
                    center = center
                )

                // Outer segmented tech ring
                rotate(degrees = slowRotation, pivot = center) {
                    val ringRadius = maxRadius * 0.84f
                    val arcRectSize = Size(ringRadius * 2, ringRadius * 2)
                    val topLeft = Offset(center.x - ringRadius, center.y - ringRadius)
                    val strokeWidth = 2.5.dp.toPx()

                    for (i in 0 until 4) {
                        drawArc(
                            color = primaryColor.copy(alpha = 0.65f),
                            startAngle = i * 90f + 10f,
                            sweepAngle = 62f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcRectSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }

                // Counter-rotating secondary orbital ring
                rotate(degrees = reverseRotation, pivot = center) {
                    val midRadius = maxRadius * 0.68f
                    val arcRectSize = Size(midRadius * 2, midRadius * 2)
                    val topLeft = Offset(center.x - midRadius, center.y - midRadius)
                    val strokeWidth = 3.5.dp.toPx()

                    for (i in 0 until 3) {
                        drawArc(
                            color = secondaryColor.copy(alpha = 0.8f),
                            startAngle = i * 120f + 16f,
                            sweepAngle = 78f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcRectSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }

                // Voice/Audio reactive inner ring
                val waveRadius = maxRadius * 0.50f * (if (state == JarvisCoreState.LISTENING) 1f + smoothAudio * 0.22f else breathingScale)
                drawCircle(
                    color = primaryColor.copy(alpha = 0.45f),
                    radius = waveRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                // Core energy sphere
                val coreRadius = maxRadius * 0.34f * (0.95f + smoothAudio * 0.16f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.92f),
                            primaryColor,
                            secondaryColor.copy(alpha = 0.4f)
                        ),
                        center = center,
                        radius = coreRadius
                    ),
                    radius = coreRadius,
                    center = center
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stateLabel,
            style = MaterialTheme.typography.labelMedium,
            color = primaryColor
        )
    }
}
