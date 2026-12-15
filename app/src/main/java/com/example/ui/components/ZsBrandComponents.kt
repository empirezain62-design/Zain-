package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalZsNexusColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class OrbState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

internal object OrbRotationTimings {
    fun primaryOrbitDurationMs(orbState: OrbState): Int = when (orbState) {
        OrbState.THINKING -> 320
        OrbState.LISTENING -> 400
        OrbState.SPEAKING -> 440
        OrbState.IDLE -> 680
    }

    fun counterOrbitDurationMs(orbState: OrbState): Int = when (orbState) {
        OrbState.THINKING -> 220
        OrbState.LISTENING -> 280
        OrbState.SPEAKING -> 310
        OrbState.IDLE -> 460
    }

    fun gyroRingDurationMs(orbState: OrbState): Int = when (orbState) {
        OrbState.THINKING -> 160
        OrbState.LISTENING -> 200
        OrbState.SPEAKING -> 220
        OrbState.IDLE -> 320
    }
}

@Composable
fun NexusReactiveBackdrop(
    orbState: OrbState = OrbState.IDLE,
    modifier: Modifier = Modifier
) {
    val colors = LocalZsNexusColors.current
    val transition = rememberInfiniteTransition(label = "nexus_backdrop")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "backdrop_drift"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (orbState == OrbState.IDLE) 4200 else 1600,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "backdrop_pulse"
    )

    Canvas(
        modifier = modifier.background(colors.background)
    ) {
        val w = size.width
        val h = size.height
        val activeBoost = if (orbState == OrbState.IDLE) 1f else 1.45f
        val topAlpha = (if (colors.isDark) 0.14f else 0.09f) * activeBoost
        val cyanAlpha = (if (colors.isDark) 0.10f else 0.06f) * activeBoost
        val crimsonAlpha = when (orbState) {
            OrbState.LISTENING -> 0.18f
            OrbState.THINKING -> 0.12f
            else -> if (colors.isDark) 0.08f else 0.04f
        }

        // Top sovereign gold reactor bloom
        val goldCenter = Offset(
            x = w * (0.5f + 0.06f * cos(drift)),
            y = h * (0.14f + 0.03f * sin(drift))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colors.goldLight.copy(alpha = topAlpha * 0.7f),
                    colors.goldPrimary.copy(alpha = topAlpha),
                    Color.Transparent
                ),
                center = goldCenter,
                radius = size.maxDimension * 0.62f * pulse
            ),
            radius = size.maxDimension * 0.62f * pulse,
            center = goldCenter
        )

        // Electric cyan side aura
        val cyanCenter = Offset(
            x = w * (0.88f + 0.05f * sin(drift)),
            y = h * (0.45f + 0.05f * cos(drift))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colors.cyberCyan.copy(alpha = cyanAlpha),
                    Color.Transparent
                ),
                center = cyanCenter,
                radius = size.maxDimension * 0.46f
            ),
            radius = size.maxDimension * 0.46f,
            center = cyanCenter
        )

        // Dangerous crimson-ember lower glow
        val crimsonCenter = Offset(
            x = w * (0.12f + 0.05f * cos(drift + 1.5f)),
            y = h * (0.84f + 0.04f * sin(drift))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colors.emberCrimson.copy(alpha = crimsonAlpha),
                    Color.Transparent
                ),
                center = crimsonCenter,
                radius = size.maxDimension * 0.50f
            ),
            radius = size.maxDimension * 0.50f,
            center = crimsonCenter
        )

        // Precision tactical cyber-grid lines (ultra-subtle for clean contrast)
        val gridAlpha = if (colors.isDark) 0.038f else 0.03f
        val gridColor = colors.goldPrimary.copy(alpha = gridAlpha)
        val step = 52.dp.toPx()
        var gx = 0f
        while (gx <= w) {
            drawLine(
                color = gridColor,
                start = Offset(gx, 0f),
                end = Offset(gx, h),
                strokeWidth = 1f
            )
            gx += step
        }
        var gy = 0f
        while (gy <= h) {
            drawLine(
                color = gridColor,
                start = Offset(0f, gy),
                end = Offset(w, gy),
                strokeWidth = 1f
            )
            gy += step
        }

        // Drifting neural micro-sparks
        val sparkBaseAlpha = if (colors.isDark) 0.36f else 0.22f
        for (i in 0 until 10) {
            val seed = i * 1.37f
            val sx = w * ((0.11f * i + 0.07f * sin(drift + seed)) % 1f).let { if (it < 0f) it + 1f else it }
            val sy = h * ((0.097f * i + 0.05f * cos(drift * 0.8f + seed)) % 1f).let { if (it < 0f) it + 1f else it }
            val sparkColor = when (i % 3) {
                0 -> colors.goldLight.copy(alpha = sparkBaseAlpha)
                1 -> colors.cyberCyan.copy(alpha = sparkBaseAlpha * 0.85f)
                else -> colors.emberCrimson.copy(alpha = sparkBaseAlpha * 0.7f)
            }
            drawCircle(
                color = sparkColor,
                radius = (1.3f + (i % 3) * 0.6f).dp.toPx(),
                center = Offset(sx, sy)
            )
        }
    }
}

fun Modifier.hudCornerAccents(
    primaryColor: Color,
    secondaryColor: Color = primaryColor,
    cornerLength: Dp = 11.dp,
    strokeWidth: Dp = 1.6.dp
): Modifier = this.drawWithContent {
    drawContent()
    val len = cornerLength.toPx()
    val sw = strokeWidth.toPx()
    val inset = sw * 0.5f

    // Top-left bracket
    drawLine(primaryColor, Offset(inset, inset), Offset(inset + len, inset), sw, StrokeCap.Round)
    drawLine(primaryColor, Offset(inset, inset), Offset(inset, inset + len), sw, StrokeCap.Round)

    // Top-right bracket
    drawLine(secondaryColor, Offset(size.width - inset, inset), Offset(size.width - inset - len, inset), sw, StrokeCap.Round)
    drawLine(secondaryColor, Offset(size.width - inset, inset), Offset(size.width - inset, inset + len), sw, StrokeCap.Round)

    // Bottom-left bracket
    drawLine(secondaryColor, Offset(inset, size.height - inset), Offset(inset + len, size.height - inset), sw, StrokeCap.Round)
    drawLine(secondaryColor, Offset(inset, size.height - inset), Offset(inset, size.height - inset - len), sw, StrokeCap.Round)

    // Bottom-right bracket
    drawLine(primaryColor, Offset(size.width - inset, size.height - inset), Offset(size.width - inset - len, size.height - inset), sw, StrokeCap.Round)
    drawLine(primaryColor, Offset(size.width - inset, size.height - inset), Offset(size.width - inset, size.height - inset - len), sw, StrokeCap.Round)
}

@Composable
fun LiveStatusBadge(
    orbState: OrbState,
    modifier: Modifier = Modifier
) {
    val colors = LocalZsNexusColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "status_dot")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (orbState == OrbState.IDLE) 1200 else 420),
            repeatMode = RepeatMode.Reverse
        ),
        label = "status_dot_alpha"
    )

    val (dotColor, label) = when (orbState) {
        OrbState.IDLE -> colors.cyberCyan to "ONLINE"
        OrbState.LISTENING -> colors.emberCrimson to "LISTENING"
        OrbState.THINKING -> colors.goldLight to "THINKING"
        OrbState.SPEAKING -> colors.goldPrimary to "SPEAKING"
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(dotColor.copy(alpha = 0.12f))
            .border(1.dp, dotColor.copy(alpha = 0.42f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = dotAlpha))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = dotColor
        )
    }
}

@Composable
fun ZsMonogramLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val colors = LocalZsNexusColors.current
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "ZS Nexus AI royal gold emblem" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val radius = minOf(w, h) * 0.45f

        val goldBrush = Brush.linearGradient(
            colors = listOf(colors.goldLight, colors.goldPrimary, colors.emberCrimson.copy(alpha = 0.7f), colors.goldDeep),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )

        // Ambient dual cyber-gold halo behind emblem
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colors.goldPrimary.copy(alpha = 0.34f),
                    colors.cyberCyan.copy(alpha = 0.10f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = minOf(w, h) * 0.56f
            ),
            radius = minOf(w, h) * 0.56f,
            center = Offset(cx, cy)
        )

        // Dark armored medallion backdrop
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.cardElevated, colors.background),
                center = Offset(cx, cy),
                radius = radius * 1.04f
            ),
            radius = radius * 1.04f,
            center = Offset(cx, cy)
        )

        // Octagonal outer royal crest
        val octPath = Path()
        val sides = 8
        for (i in 0 until sides) {
            val angle = Math.toRadians((i * 45.0) - 22.5)
            val px = cx + (radius * cos(angle)).toFloat()
            val py = cy + (radius * sin(angle)).toFloat()
            if (i == 0) octPath.moveTo(px, py) else octPath.lineTo(px, py)
        }
        octPath.close()
        drawPath(
            path = octPath,
            brush = goldBrush,
            style = Stroke(width = w * 0.052f, join = StrokeJoin.Miter)
        )

        // Inner cyber cyan bevel
        val innerOctPath = Path()
        val innerRadius = radius * 0.84f
        for (i in 0 until sides) {
            val angle = Math.toRadians((i * 45.0) - 22.5)
            val px = cx + (innerRadius * cos(angle)).toFloat()
            val py = cy + (innerRadius * sin(angle)).toFloat()
            if (i == 0) innerOctPath.moveTo(px, py) else innerOctPath.lineTo(px, py)
        }
        innerOctPath.close()
        drawPath(
            path = innerOctPath,
            color = colors.cyberCyan.copy(alpha = 0.36f),
            style = Stroke(width = w * 0.016f, join = StrokeJoin.Miter)
        )

        // Precision geometric 'Z'
        val zStroke = w * 0.088f
        val zPath = Path().apply {
            moveTo(w * 0.25f, h * 0.34f)
            lineTo(w * 0.54f, h * 0.34f)
            lineTo(w * 0.27f, h * 0.66f)
            lineTo(w * 0.50f, h * 0.66f)
        }
        drawPath(
            path = zPath,
            brush = Brush.linearGradient(
                colors = listOf(colors.goldLight, colors.goldPrimary),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            style = Stroke(width = zStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Interlocking geometric 'S'
        val sPath = Path().apply {
            moveTo(w * 0.74f, h * 0.35f)
            lineTo(w * 0.56f, h * 0.35f)
            lineTo(w * 0.48f, h * 0.49f)
            lineTo(w * 0.72f, h * 0.49f)
            lineTo(w * 0.72f, h * 0.66f)
            lineTo(w * 0.49f, h * 0.66f)
        }
        drawPath(
            path = sPath,
            brush = Brush.linearGradient(
                colors = listOf(colors.cyberCyan, colors.goldLight),
                start = Offset(w * 0.4f, h * 0.3f),
                end = Offset(w * 0.8f, h * 0.7f)
            ),
            style = Stroke(width = zStroke * 0.88f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun GoldenAiOrb(
    orbState: OrbState,
    rmsLevel: Float = 0f,
    size: Dp = 152.dp,
    modifier: Modifier = Modifier
) {
    val colors = LocalZsNexusColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "golden_orb")

    val orbitDuration = OrbRotationTimings.primaryOrbitDurationMs(orbState)
    val counterDuration = OrbRotationTimings.counterOrbitDurationMs(orbState)
    val gyroDuration = OrbRotationTimings.gyroRingDurationMs(orbState)

    val rotation1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = orbitDuration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_1"
    )

    val rotation2 by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = counterDuration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_2"
    )

    val rotation3 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = gyroDuration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_3"
    )

    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (orbState == OrbState.IDLE) 1300 else 580,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val dynamicBoost = if (orbState == OrbState.LISTENING) 1f + (rmsLevel * 0.16f) else 1f
    val scale = pulse * dynamicBoost

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "ZS Nexus AI Golden Intelligence Orb" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val minDim = minOf(w, h)
        val center = Offset(w / 2f, h / 2f)
        val baseRadius = minDim * 0.215f * scale

        val aquaAccent = colors.cyberCyan
        val crimsonAccent = colors.emberCrimson
        val platinumHighlight = Color(0xFFFFFAEB)

        // Outer high-voltage reactor aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    aquaAccent.copy(alpha = if (orbState == OrbState.IDLE) 0.18f else 0.32f),
                    colors.goldPrimary.copy(alpha = if (orbState == OrbState.IDLE) 0.26f else 0.42f),
                    crimsonAccent.copy(alpha = if (orbState == OrbState.LISTENING) 0.28f else 0.14f),
                    Color.Transparent
                ),
                center = center,
                radius = minDim * 0.50f * scale
            ),
            radius = minDim * 0.50f * scale,
            center = center
        )

        // Calibrated HUD telemetry tick ring (rotates slowly via rotation1 * 0.25)
        rotate(degrees = rotation1 * 0.25f, pivot = center) {
            val tickOuter = minDim * 0.485f
            val tickInnerShort = minDim * 0.462f
            val tickInnerLong = minDim * 0.448f
            for (t in 0 until 24) {
                val angle = Math.toRadians(t * 15.0)
                val isMajor = t % 6 == 0
                val innerR = if (isMajor) tickInnerLong else tickInnerShort
                val start = Offset(
                    center.x + (innerR * cos(angle)).toFloat(),
                    center.y + (innerR * sin(angle)).toFloat()
                )
                val end = Offset(
                    center.x + (tickOuter * cos(angle)).toFloat(),
                    center.y + (tickOuter * sin(angle)).toFloat()
                )
                drawLine(
                    color = when {
                        isMajor -> crimsonAccent.copy(alpha = 0.85f)
                        t % 2 == 0 -> aquaAccent.copy(alpha = 0.55f)
                        else -> colors.goldLight.copy(alpha = 0.45f)
                    },
                    start = start,
                    end = end,
                    strokeWidth = (minDim * if (isMajor) 0.012f else 0.006f).coerceAtLeast(1f),
                    cap = StrokeCap.Round
                )
            }
        }

        // Layer 1: Fast-rotating 8-point Sacred Star Mandala & Diamond Vertices
        rotate(degrees = rotation1, pivot = center) {
            val outerDiamondRadius = minDim * 0.425f
            val innerPinchRadius = minDim * 0.335f
            val starPath = Path()
            val starPoints = 16
            for (i in 0 until starPoints) {
                val angle = Math.toRadians(i * (360.0 / starPoints))
                val r = if (i % 2 == 0) outerDiamondRadius else innerPinchRadius
                val px = center.x + (r * cos(angle)).toFloat()
                val py = center.y + (r * sin(angle)).toFloat()
                if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
            }
            starPath.close()
            drawPath(
                path = starPath,
                brush = Brush.sweepGradient(
                    colors = listOf(
                        colors.goldLight,
                        aquaAccent.copy(alpha = 0.90f),
                        crimsonAccent.copy(alpha = 0.88f),
                        colors.goldPrimary,
                        colors.goldLight
                    ),
                    center = center
                ),
                style = Stroke(
                    width = (minDim * 0.014f).coerceAtLeast(1.3f),
                    join = StrokeJoin.Round
                )
            )

            // Four luminous cardinal reactor jewels
            for (k in 0 until 4) {
                val angle = Math.toRadians(k * 90.0)
                val nx = center.x + (outerDiamondRadius * cos(angle)).toFloat()
                val ny = center.y + (outerDiamondRadius * sin(angle)).toFloat()
                val jewelColor = when (k) {
                    1 -> aquaAccent
                    3 -> crimsonAccent
                    else -> platinumHighlight
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            jewelColor,
                            jewelColor.copy(alpha = 0.25f),
                            Color.Transparent
                        ),
                        center = Offset(nx, ny),
                        radius = minDim * 0.052f
                    ),
                    radius = minDim * 0.052f,
                    center = Offset(nx, ny)
                )
                drawCircle(
                    color = jewelColor,
                    radius = (minDim * 0.017f).coerceAtLeast(1.3f),
                    center = Offset(nx, ny)
                )
            }
        }

        // Layer 2: Counter-rotating Tri-Blade Plasma Vortex Arcs (120 degrees apart)
        rotate(degrees = rotation2, pivot = center) {
            val vortexRadius = minDim * 0.34f
            val bladeSweep = 82f
            for (b in 0 until 3) {
                val startAngle = b * 120f
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            crimsonAccent.copy(alpha = 0.78f),
                            colors.goldLight,
                            aquaAccent,
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = startAngle,
                    sweepAngle = bladeSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - vortexRadius, center.y - vortexRadius),
                    size = Size(vortexRadius * 2f, vortexRadius * 2f),
                    style = Stroke(width = (minDim * 0.023f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
                )
            }
        }

        // Layer 3: Ultra-fast Inner Rotating Hexagon Crystal & Vertices
        rotate(degrees = rotation3, pivot = center) {
            val hexRadius = minDim * 0.275f
            val hexPath = Path()
            for (i in 0 until 6) {
                val angle = Math.toRadians(i * 60.0)
                val px = center.x + (hexRadius * cos(angle)).toFloat()
                val py = center.y + (hexRadius * sin(angle)).toFloat()
                if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
            }
            hexPath.close()
            drawPath(
                path = hexPath,
                brush = Brush.linearGradient(
                    colors = listOf(aquaAccent, colors.goldLight, crimsonAccent),
                    start = Offset(center.x - hexRadius, center.y - hexRadius),
                    end = Offset(center.x + hexRadius, center.y + hexRadius)
                ),
                style = Stroke(width = (minDim * 0.013f).coerceAtLeast(1.2f), join = StrokeJoin.Round)
            )

            for (i in 0 until 6) {
                val angle = Math.toRadians(i * 60.0)
                val sx = center.x + (hexRadius * cos(angle)).toFloat()
                val sy = center.y + (hexRadius * sin(angle)).toFloat()
                drawCircle(
                    color = when (i % 3) {
                        0 -> platinumHighlight
                        1 -> aquaAccent
                        else -> crimsonAccent
                    },
                    radius = (minDim * 0.015f).coerceAtLeast(1.1f),
                    center = Offset(sx, sy)
                )
            }
        }

        // Core armored prismatic sphere
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF283A42),
                    Color(0xFF161822),
                    Color(0xFF0A0B10)
                ),
                center = Offset(center.x - baseRadius * 0.20f, center.y - baseRadius * 0.22f),
                radius = baseRadius * 1.35f
            ),
            radius = baseRadius,
            center = center
        )

        // Imprinted Robotic Neural Brain Silhouette inside the core
        val brainW = baseRadius * 1.18f
        val brainH = baseRadius * 0.96f
        val brainTop = center.y - brainH * 0.56f
        val leftLobe = Path().apply {
            moveTo(center.x - brainW * 0.04f, brainTop + brainH * 0.14f)
            cubicTo(
                center.x - brainW * 0.42f, brainTop - brainH * 0.02f,
                center.x - brainW * 0.56f, brainTop + brainH * 0.34f,
                center.x - brainW * 0.44f, brainTop + brainH * 0.58f
            )
            cubicTo(
                center.x - brainW * 0.52f, brainTop + brainH * 0.84f,
                center.x - brainW * 0.18f, brainTop + brainH * 0.98f,
                center.x - brainW * 0.04f, brainTop + brainH * 0.82f
            )
        }
        val rightLobe = Path().apply {
            moveTo(center.x + brainW * 0.04f, brainTop + brainH * 0.14f)
            cubicTo(
                center.x + brainW * 0.42f, brainTop - brainH * 0.02f,
                center.x + brainW * 0.56f, brainTop + brainH * 0.34f,
                center.x + brainW * 0.44f, brainTop + brainH * 0.58f
            )
            cubicTo(
                center.x + brainW * 0.52f, brainTop + brainH * 0.84f,
                center.x + brainW * 0.18f, brainTop + brainH * 0.98f,
                center.x + brainW * 0.04f, brainTop + brainH * 0.82f
            )
        }
        val brainStroke = (minDim * 0.011f).coerceAtLeast(1.1f)
        drawPath(
            path = leftLobe,
            color = aquaAccent.copy(alpha = 0.88f),
            style = Stroke(width = brainStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = rightLobe,
            color = aquaAccent.copy(alpha = 0.88f),
            style = Stroke(width = brainStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Robotic neural circuit stems & synaptic nodes on both hemispheres
        val nodeRadius = (minDim * 0.011f).coerceAtLeast(1.0f)
        val circuitStroke = (minDim * 0.008f).coerceAtLeast(0.9f)
        val leftNode1 = Offset(center.x - brainW * 0.30f, brainTop + brainH * 0.30f)
        val leftNode2 = Offset(center.x - brainW * 0.32f, brainTop + brainH * 0.64f)
        val rightNode1 = Offset(center.x + brainW * 0.30f, brainTop + brainH * 0.30f)
        val rightNode2 = Offset(center.x + brainW * 0.32f, brainTop + brainH * 0.64f)
        drawLine(aquaAccent.copy(alpha = 0.65f), Offset(center.x - brainW * 0.06f, brainTop + brainH * 0.38f), leftNode1, circuitStroke, StrokeCap.Round)
        drawLine(aquaAccent.copy(alpha = 0.65f), Offset(center.x - brainW * 0.06f, brainTop + brainH * 0.58f), leftNode2, circuitStroke, StrokeCap.Round)
        drawLine(aquaAccent.copy(alpha = 0.65f), Offset(center.x + brainW * 0.06f, brainTop + brainH * 0.38f), rightNode1, circuitStroke, StrokeCap.Round)
        drawLine(aquaAccent.copy(alpha = 0.65f), Offset(center.x + brainW * 0.06f, brainTop + brainH * 0.58f), rightNode2, circuitStroke, StrokeCap.Round)
        listOf(leftNode1, leftNode2, rightNode1, rightNode2).forEach { pt ->
            drawCircle(color = platinumHighlight, radius = nodeRadius, center = pt)
        }

        // Robotic antenna / neural stem crown & base connector
        drawLine(
            color = crimsonAccent.copy(alpha = 0.85f),
            start = Offset(center.x, brainTop + brainH * 0.06f),
            end = Offset(center.x, brainTop - brainH * 0.14f),
            strokeWidth = circuitStroke,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = crimsonAccent,
            radius = nodeRadius * 1.15f,
            center = Offset(center.x, brainTop - brainH * 0.16f)
        )

        // Bold Geometric 'ZS' Monogram etched across the Robotic Brain Reactor
        val zsW = baseRadius * 0.92f
        val zsH = baseRadius * 0.56f
        val zsStroke = (minDim * 0.017f).coerceAtLeast(1.4f)
        val zCorePath = Path().apply {
            moveTo(center.x - zsW * 0.52f, center.y - zsH * 0.44f)
            lineTo(center.x - zsW * 0.06f, center.y - zsH * 0.44f)
            lineTo(center.x - zsW * 0.48f, center.y + zsH * 0.44f)
            lineTo(center.x - zsW * 0.04f, center.y + zsH * 0.44f)
        }
        drawPath(
            path = zCorePath,
            brush = Brush.linearGradient(
                colors = listOf(platinumHighlight, colors.goldLight, colors.goldPrimary),
                start = Offset(center.x - zsW, center.y - zsH),
                end = Offset(center.x, center.y + zsH)
            ),
            style = Stroke(width = zsStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val sCorePath = Path().apply {
            moveTo(center.x + zsW * 0.52f, center.y - zsH * 0.44f)
            lineTo(center.x + zsW * 0.14f, center.y - zsH * 0.44f)
            lineTo(center.x + zsW * 0.08f, center.y)
            lineTo(center.x + zsW * 0.50f, center.y)
            lineTo(center.x + zsW * 0.46f, center.y + zsH * 0.44f)
            lineTo(center.x + zsW * 0.08f, center.y + zsH * 0.44f)
        }
        drawPath(
            path = sCorePath,
            brush = Brush.linearGradient(
                colors = listOf(colors.goldLight, platinumHighlight, aquaAccent),
                start = Offset(center.x, center.y - zsH),
                end = Offset(center.x + zsW, center.y + zsH)
            ),
            style = Stroke(width = zsStroke * 0.95f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Subtle specular lens sheen
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(center.x - baseRadius * 0.34f, center.y - baseRadius * 0.36f),
                radius = baseRadius * 0.42f
            ),
            radius = baseRadius * 0.42f,
            center = Offset(center.x - baseRadius * 0.34f, center.y - baseRadius * 0.36f)
        )

        // Outer prismatic core rim
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    colors.goldLight,
                    aquaAccent.copy(alpha = 0.95f),
                    crimsonAccent.copy(alpha = 0.80f),
                    colors.goldLight
                ),
                center = center
            ),
            radius = baseRadius * 0.99f,
            center = center,
            style = Stroke(width = (minDim * 0.017f).coerceAtLeast(1.4f))
        )
    }
}

@Composable
fun IntelligentTypingIndicator(
    label: String = "ZS Nexus is thinking",
    modifier: Modifier = Modifier
) {
    val colors = LocalZsNexusColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "neural_equalizer")

    val wave1 by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, delayMillis = 0), RepeatMode.Reverse),
        label = "wave1"
    )
    val wave2 by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, delayMillis = 120), RepeatMode.Reverse),
        label = "wave2"
    )
    val wave3 by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, delayMillis = 240), RepeatMode.Reverse),
        label = "wave3"
    )
    val wave4 by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, delayMillis = 360), RepeatMode.Reverse),
        label = "wave4"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(colors.glassSurface, colors.cardElevated.copy(alpha = 0.95f))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        colors.cyberCyan.copy(alpha = 0.65f),
                        colors.goldLight.copy(alpha = 0.6f),
                        colors.emberCrimson.copy(alpha = 0.5f)
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .hudCornerAccents(
                primaryColor = colors.goldLight.copy(alpha = 0.8f),
                secondaryColor = colors.cyberCyan.copy(alpha = 0.8f),
                cornerLength = 8.dp
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GoldenAiOrb(
            orbState = OrbState.THINKING,
            size = 36.dp
        )

        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.goldLight
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf(wave1, wave2, wave3, wave4).forEachIndexed { idx, level ->
                val barColor = when (idx % 3) {
                    0 -> colors.goldLight
                    1 -> colors.cyberCyan
                    else -> colors.emberCrimson
                }
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height((6f + 14f * level).dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(barColor)
                )
            }
        }
    }
}
