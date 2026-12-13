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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.CoreVisualState
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.TacticalAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HolographicCoreCanvas(
    coreState: CoreVisualState,
    voiceRms: Float,
    onCoreTap: () -> Unit,
    modifier: Modifier = Modifier,
    coreSize: Dp = 236.dp
) {
    val targetPrimary = when (coreState) {
        CoreVisualState.IDLE -> ArcCyan
        CoreVisualState.LISTENING -> ElectricCobalt
        CoreVisualState.THINKING -> TacticalAmber
        CoreVisualState.SPEAKING -> EmeraldOnline
        CoreVisualState.ALERT -> AlertCrimson
    }

    val coreColor by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = tween(350),
        label = "coreColor"
    )
    val secondaryColor = MaterialTheme.colorScheme.secondary

    val infiniteTransition = rememberInfiniteTransition(label = "holoCore")
    val slowAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slowAngle"
    )
    val fastAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fastAngle"
    )
    val pulseFactor by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseFactor"
    )
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val smoothRms by animateFloatAsState(
        targetValue = when (coreState) {
            CoreVisualState.LISTENING -> voiceRms.coerceIn(0.12f, 1f)
            CoreVisualState.SPEAKING -> 0.55f
            CoreVisualState.THINKING -> 0.42f
            CoreVisualState.ALERT -> 0.48f
            CoreVisualState.IDLE -> 0.14f
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "smoothRms"
    )

    val speedBoost = if (coreState == CoreVisualState.THINKING) 2.2f else 1f
    val interactionSource = remember { MutableInteractionSource() }

    val stateDescription = when (coreState) {
        CoreVisualState.IDLE -> "Tap holographic core to activate voice listening"
        CoreVisualState.LISTENING -> "Listening to voice command, tap to stop"
        CoreVisualState.THINKING -> "AI core processing command"
        CoreVisualState.SPEAKING -> "AI core speaking response, tap to interrupt"
        CoreVisualState.ALERT -> "System alert active, tap to speak"
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(coreSize)
            .clip(CircleShape)
            .testTag("holographic_core_button")
            .semantics { contentDescription = stateDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = coreColor),
                role = Role.Button,
                onClick = onCoreTap
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f

            // 1. Deep atmospheric holographic aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.28f * pulseFactor),
                        coreColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )

            // 2. Outer calibrated HUD tick marks
            val tickOuterR = maxR * 0.94f
            val tickCount = 60
            rotate(degrees = slowAngle * 0.35f * speedBoost, pivot = center) {
                for (i in 0 until tickCount) {
                    val angleRad = (i * (360f / tickCount)) * (PI / 180.0)
                    val isMajor = i % 5 == 0
                    val tickLen = if (isMajor) maxR * 0.06f else maxR * 0.03f
                    val startR = tickOuterR - tickLen
                    val start = Offset(
                        x = center.x + (startR * cos(angleRad)).toFloat(),
                        y = center.y + (startR * sin(angleRad)).toFloat()
                    )
                    val end = Offset(
                        x = center.x + (tickOuterR * cos(angleRad)).toFloat(),
                        y = center.y + (tickOuterR * sin(angleRad)).toFloat()
                    )
                    drawLine(
                        color = coreColor.copy(alpha = if (isMajor) 0.72f else 0.26f),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) 2.2f else 1.2f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // 3. Outer segmented orbital arcs
            val outerArcR = maxR * 0.82f
            rotate(degrees = slowAngle * speedBoost, pivot = center) {
                val arcSize = Size(outerArcR * 2f, outerArcR * 2f)
                val topLeft = Offset(center.x - outerArcR, center.y - outerArcR)
                for (seg in 0 until 3) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.75f),
                        startAngle = seg * 120f + 10f,
                        sweepAngle = 82f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                    )
                }
            }

            // 4. Counter-rotating inner orbital ring
            val midArcR = maxR * 0.69f
            rotate(degrees = fastAngle * speedBoost, pivot = center) {
                val arcSize = Size(midArcR * 2f, midArcR * 2f)
                val topLeft = Offset(center.x - midArcR, center.y - midArcR)
                for (seg in 0 until 4) {
                    drawArc(
                        color = secondaryColor.copy(alpha = 0.55f),
                        startAngle = seg * 90f + 14f,
                        sweepAngle = 52f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                    )
                }
            }

            // 5. 3D-tilted holographic gyroscope ellipses
            val gyroR = maxR * 0.58f
            for (tilt in listOf(-28f, 34f)) {
                rotate(degrees = slowAngle * 0.8f + tilt, pivot = center) {
                    drawOval(
                        color = coreColor.copy(alpha = 0.30f),
                        topLeft = Offset(center.x - gyroR, center.y - gyroR * 0.42f),
                        size = Size(gyroR * 2f, gyroR * 0.84f),
                        style = Stroke(width = 1.6f)
                    )
                }
            }

            // 6. Reactive audio frequency bars around inner core
            val barBaseR = maxR * 0.44f
            val barCount = 48
            for (i in 0 until barCount) {
                val angle = (i * (2f * PI / barCount)).toFloat()
                val harmonic = (0.5f + 0.5f * sin(wavePhase * 2f + i * 0.55f))
                val barLen = maxR * (0.03f + 0.14f * smoothRms * harmonic)
                val p1 = Offset(
                    x = center.x + barBaseR * cos(angle),
                    y = center.y + barBaseR * sin(angle)
                )
                val p2 = Offset(
                    x = center.x + (barBaseR + barLen) * cos(angle),
                    y = center.y + (barBaseR + barLen) * sin(angle)
                )
                drawLine(
                    color = coreColor.copy(alpha = 0.55f + 0.4f * harmonic),
                    start = p1,
                    end = p2,
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round
                )
            }

            // 7. Central reactor ring + luminous nucleus
            val nucleusR = maxR * 0.32f * (0.96f + 0.08f * smoothRms)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.52f),
                        coreColor.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = nucleusR * 1.4f
                ),
                radius = nucleusR * 1.4f,
                center = center
            )
            drawCircle(
                color = coreColor.copy(alpha = 0.9f),
                radius = nucleusR,
                center = center,
                style = Stroke(width = 3f)
            )
        }

        val centerIcon = when (coreState) {
            CoreVisualState.LISTENING -> Icons.Filled.GraphicEq
            CoreVisualState.THINKING -> Icons.Filled.Memory
            CoreVisualState.SPEAKING -> Icons.Filled.GraphicEq
            CoreVisualState.ALERT -> Icons.Filled.WarningAmber
            CoreVisualState.IDLE -> Icons.Filled.Mic
        }
        Icon(
            imageVector = centerIcon,
            contentDescription = null,
            tint = coreColor,
            modifier = Modifier.size(34.dp)
        )
    }
}
