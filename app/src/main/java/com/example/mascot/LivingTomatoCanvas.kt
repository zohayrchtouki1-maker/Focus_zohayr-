package com.example.mascot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Modular 60fps animated vector Red Tomato mascot with independent part rigs:
 * body, eyes, pupils, eyebrows, mouth, hands/arms, feet, and green leafy stem.
 */
@Composable
fun LivingTomatoCanvas(
    state: TomatoState,
    transitionId: Long = 0L,
    size: Dp = 76.dp,
    modifier: Modifier = Modifier
) {
    LivingTomatoEngine(
        state = state,
        transitionId = transitionId,
        size = size,
        modifier = modifier
    )
}

@Composable
fun LivingTomatoEngine(
    state: TomatoState,
    transitionId: Long = 0L,
    size: Dp = 76.dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "tomato_infinite")

    // Continuous ambient oscillators
    val breathePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )
    val fastPulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fastPulse"
    )
    val floatCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "floatCycle"
    )

    // Spring-animated rig properties
    val scaleX = remember { Animatable(1f) }
    val scaleY = remember { Animatable(1f) }
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    val rotationDeg = remember { Animatable(0f) }
    val leafWiltDeg = remember { Animatable(0f) }
    val glassesSlide = remember { Animatable(0f) }
    val crownAlpha = remember { Animatable(0f) }
    val particleProgress = remember { Animatable(0f) }

    // Blink & glance state for natural life
    var isBlinking by remember { mutableStateOf(false) }
    var pupilGlanceX by remember { mutableFloatStateOf(0f) }
    var pupilGlanceY by remember { mutableFloatStateOf(0f) }

    // Random blink + subtle pupil glance loop in IDLE_BREATHE
    LaunchedEffect(state) {
        if (state == TomatoState.IDLE_BREATHE) {
            while (true) {
                delay(Random.nextLong(2800L, 4800L))
                isBlinking = true
                delay(115L)
                isBlinking = false
                if (Random.nextFloat() < 0.55f) {
                    pupilGlanceX = (Random.nextFloat() - 0.5f) * 2.2f
                    pupilGlanceY = (Random.nextFloat() - 0.5f) * 1.2f
                    delay(900L)
                    pupilGlanceX = 0f
                    pupilGlanceY = 0f
                }
            }
        } else {
            isBlinking = false
            pupilGlanceX = 0f
            pupilGlanceY = 0f
        }
    }

    // State-driven choreography with spring physics
    LaunchedEffect(state, transitionId) {
        try {
            when (state) {
                TomatoState.IDLE_BREATHE -> {
                    launch { scaleX.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow)) }
                    launch { scaleY.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow)) }
                    launch { offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                    launch { offsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                    launch { rotationDeg.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                    launch { leafWiltDeg.animateTo(0f, spring(stiffness = Spring.StiffnessLow)) }
                    launch { glassesSlide.animateTo(0f, tween(220)) }
                    launch { crownAlpha.animateTo(0f, tween(220)) }
                    launch { particleProgress.snapTo(0f) }
                }

                TomatoState.PEEK_EDGE -> {
                    launch { glassesSlide.animateTo(0f, tween(150)) }
                    launch { crownAlpha.animateTo(0f, tween(150)) }
                    launch { leafWiltDeg.animateTo(0f, tween(150)) }
                    launch { offsetX.snapTo(26f) }
                    launch { offsetX.animateTo(8f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)) }
                    launch { rotationDeg.animateTo(-15f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) }
                    delay(350L)
                    isBlinking = true; delay(100L); isBlinking = false
                    delay(180L)
                    isBlinking = true; delay(100L); isBlinking = false
                }

                TomatoState.CELEBRATE_CLAP -> {
                    launch { glassesSlide.animateTo(0f, tween(120)) }
                    launch { crownAlpha.animateTo(0f, tween(120)) }
                    launch { rotationDeg.animateTo(0f, spring()) }
                    launch { particleProgress.snapTo(0f) }
                    launch { particleProgress.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
                    launch {
                        offsetY.animateTo(-18f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                        offsetY.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
                    }
                    launch {
                        scaleX.snapTo(0.88f)
                        scaleY.snapTo(1.16f)
                        scaleX.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                    }
                    launch {
                        scaleY.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                    }
                }

                TomatoState.EPIC_VICTORY -> {
                    launch { glassesSlide.animateTo(0f, tween(120)) }
                    launch { particleProgress.snapTo(0f) }
                    launch { particleProgress.animateTo(1f, tween(1800, easing = FastOutSlowInEasing)) }
                    launch { crownAlpha.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) }
                    launch {
                        offsetY.animateTo(-22f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
                        offsetY.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
                    }
                    launch {
                        rotationDeg.snapTo(0f)
                        rotationDeg.animateTo(360f, tween(780, easing = FastOutSlowInEasing))
                        rotationDeg.snapTo(0f)
                    }
                }

                TomatoState.FURIOUS_SHAKE -> {
                    launch { glassesSlide.animateTo(0f, tween(100)) }
                    launch { crownAlpha.animateTo(0f, tween(100)) }
                    launch { rotationDeg.animateTo(0f, tween(100)) }
                    launch { particleProgress.snapTo(0f) }
                    launch { particleProgress.animateTo(1f, tween(2000, easing = LinearEasing)) }
                    repeat(6) { idx ->
                        val target = if (idx % 2 == 0) -6f else 6f
                        offsetX.animateTo(target, tween(65, easing = LinearEasing))
                    }
                    offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessHigh))
                }

                TomatoState.DEEP_FOCUS -> {
                    launch { offsetX.animateTo(0f, spring()) }
                    launch { rotationDeg.animateTo(0f, spring()) }
                    launch { crownAlpha.animateTo(0f, tween(150)) }
                    launch { leafWiltDeg.animateTo(0f, tween(200)) }
                    launch { glassesSlide.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)) }
                }

                TomatoState.SQUASH_POKE -> {
                    launch {
                        scaleX.snapTo(1.25f)
                        scaleY.snapTo(0.75f)
                        launch { scaleX.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium)) }
                        launch { scaleY.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium)) }
                    }
                }

                TomatoState.THINKING_AI -> {
                    launch { glassesSlide.animateTo(0f, tween(150)) }
                    launch { crownAlpha.animateTo(0f, tween(150)) }
                    launch { offsetX.animateTo(0f, spring()) }
                    launch { rotationDeg.animateTo(-5f, spring(stiffness = Spring.StiffnessLow)) }
                }

                TomatoState.SLEEPY_DOZE -> {
                    launch { glassesSlide.animateTo(0f, tween(200)) }
                    launch { crownAlpha.animateTo(0f, tween(200)) }
                    launch { rotationDeg.animateTo(4f, spring(stiffness = Spring.StiffnessVeryLow)) }
                    launch { leafWiltDeg.animateTo(10f, tween(600)) }
                }

                TomatoState.SAD_MELT -> {
                    launch { glassesSlide.animateTo(0f, tween(150)) }
                    launch { crownAlpha.animateTo(0f, tween(150)) }
                    launch { scaleX.animateTo(1.08f, spring(stiffness = Spring.StiffnessLow)) }
                    launch { scaleY.animateTo(0.88f, spring(stiffness = Spring.StiffnessLow)) }
                    launch { offsetY.animateTo(6f, spring(stiffness = Spring.StiffnessLow)) }
                    launch { leafWiltDeg.animateTo(24f, spring(stiffness = Spring.StiffnessLow)) }
                }

                TomatoState.HYPED_FIRE -> {
                    launch { glassesSlide.animateTo(0f, tween(120)) }
                    launch { crownAlpha.animateTo(0f, tween(120)) }
                    launch { particleProgress.snapTo(0f) }
                    launch { particleProgress.animateTo(1f, tween(1800, easing = LinearEasing)) }
                    repeat(4) {
                        offsetY.animateTo(-12f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessHigh))
                        offsetY.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessHigh))
                    }
                }

                TomatoState.SNEAK_HIDE -> {
                    launch { particleProgress.snapTo(0f) }
                    launch { particleProgress.animateTo(1f, tween(300)) }
                    launch { offsetX.animateTo(80f, tween(260, easing = FastOutSlowInEasing)) }
                    launch { scaleX.animateTo(0.6f, tween(260)) }
                    launch { scaleY.animateTo(0.6f, tween(260)) }
                }
            }
        } catch (_: Exception) {
            // Safe fallback: never crash UI on coroutine cancellation
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Compute dynamic per-state offsets & scales
        val idleScaleY = if (state == TomatoState.IDLE_BREATHE) 1f + (breathePhase * 0.04f) else 1f
        val idleScaleX = if (state == TomatoState.IDLE_BREATHE) 1f - (breathePhase * 0.015f) else 1f
        val focusBobY = if (state == TomatoState.DEEP_FOCUS) sin(floatCycle) * 4f else 0f
        val sleepyNodDeg = if (state == TomatoState.SLEEPY_DOZE) sin(floatCycle) * 5f else 0f
        val sadTrembleX = if (state == TomatoState.SAD_MELT) sin(floatCycle * 5f) * 1.4f else 0f

        val finalScaleX = scaleX.value * idleScaleX
        val finalScaleY = scaleY.value * idleScaleY
        val finalOffsetX = offsetX.value + sadTrembleX
        val finalOffsetY = offsetY.value + focusBobY
        val finalRotation = rotationDeg.value + sleepyNodDeg

        // 1. Background Aura (DEEP_FOCUS, EPIC_VICTORY, HYPED_FIRE)
        when (state) {
            TomatoState.DEEP_FOCUS -> {
                val auraRadius = w * (0.44f + fastPulse * 0.05f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = auraRadius
                    ),
                    radius = auraRadius,
                    center = Offset(w * 0.5f, h * 0.5f)
                )
            }
            TomatoState.EPIC_VICTORY -> {
                val auraRadius = w * (0.48f + fastPulse * 0.06f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFBBF24).copy(alpha = 0.36f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = auraRadius
                    ),
                    radius = auraRadius,
                    center = Offset(w * 0.5f, h * 0.5f)
                )
            }
            TomatoState.HYPED_FIRE -> {
                val auraRadius = w * (0.46f + fastPulse * 0.07f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFF97316).copy(alpha = 0.38f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = auraRadius
                    ),
                    radius = auraRadius,
                    center = Offset(w * 0.5f, h * 0.5f)
                )
            }
            else -> Unit
        }

        translate(left = finalOffsetX, top = finalOffsetY) {
            rotate(degrees = finalRotation, pivot = Offset(w * 0.5f, h * 0.52f)) {
                scale(scaleX = finalScaleX, scaleY = finalScaleY, pivot = Offset(w * 0.5f, h * 0.6f)) {

                    // 2. Little Legs & Shoes
                    val legColor = Color(0xFF4E2A2A)
                    val shoeColor = Color(0xFFE05246)
                    val legStroke = w * 0.068f
                    drawLine(
                        color = legColor,
                        start = Offset(w * 0.39f, h * 0.74f),
                        end = Offset(w * 0.36f, h * 0.90f),
                        strokeWidth = legStroke,
                        cap = StrokeCap.Round
                    )
                    drawRoundRect(
                        color = shoeColor,
                        topLeft = Offset(w * 0.24f, h * 0.86f),
                        size = Size(w * 0.16f, h * 0.09f),
                        cornerRadius = CornerRadius(w * 0.045f, w * 0.045f)
                    )
                    drawLine(
                        color = legColor,
                        start = Offset(w * 0.61f, h * 0.74f),
                        end = Offset(w * 0.64f, h * 0.90f),
                        strokeWidth = legStroke,
                        cap = StrokeCap.Round
                    )
                    drawRoundRect(
                        color = shoeColor,
                        topLeft = Offset(w * 0.60f, h * 0.86f),
                        size = Size(w * 0.16f, h * 0.09f),
                        cornerRadius = CornerRadius(w * 0.045f, w * 0.045f)
                    )

                    // 3. Plump Red Tomato Body (fiery red tint when FURIOUS_SHAKE)
                    val bodyRed = when (state) {
                        TomatoState.FURIOUS_SHAKE -> Color(0xFFFF2E1F)
                        TomatoState.SAD_MELT -> Color(0xFFD6453A)
                        else -> Color(0xFFE5483B)
                    }
                    val bodyShadow = when (state) {
                        TomatoState.FURIOUS_SHAKE -> Color(0xFFB91C1C)
                        else -> Color(0xFFC8372B)
                    }
                    drawOval(
                        color = bodyShadow,
                        topLeft = Offset(w * 0.13f, h * 0.23f),
                        size = Size(w * 0.74f, h * 0.59f)
                    )
                    drawOval(
                        color = bodyRed,
                        topLeft = Offset(w * 0.13f, h * 0.21f),
                        size = Size(w * 0.74f, h * 0.56f)
                    )
                    // Glossy highlight
                    drawOval(
                        color = Color.White.copy(alpha = 0.28f),
                        topLeft = Offset(w * 0.23f, h * 0.28f),
                        size = Size(w * 0.15f, h * 0.09f)
                    )

                    // 4. Independent Animated Hands / Arms
                    drawTomatoHands(
                        w = w,
                        h = h,
                        state = state,
                        fastPulse = fastPulse,
                        bodyShadow = bodyShadow
                    )

                    // 5. Green Leafy Stem Crown (rotates/wilts independently)
                    rotate(degrees = leafWiltDeg.value, pivot = Offset(w * 0.5f, h * 0.22f)) {
                        val leafGreen = Color(0xFF22C55E)
                        val stemDarkGreen = Color(0xFF15803D)
                        val crownPath = Path().apply {
                            moveTo(w * 0.50f, h * 0.08f)
                            lineTo(w * 0.54f, h * 0.19f)
                            lineTo(w * 0.68f, h * 0.15f)
                            lineTo(w * 0.57f, h * 0.25f)
                            lineTo(w * 0.64f, h * 0.31f)
                            lineTo(w * 0.50f, h * 0.25f)
                            lineTo(w * 0.36f, h * 0.31f)
                            lineTo(w * 0.43f, h * 0.25f)
                            lineTo(w * 0.32f, h * 0.15f)
                            lineTo(w * 0.46f, h * 0.19f)
                            close()
                        }
                        drawPath(path = crownPath, color = leafGreen)
                        drawLine(
                            color = stemDarkGreen,
                            start = Offset(w * 0.50f, h * 0.07f),
                            end = Offset(w * 0.50f, h * 0.21f),
                            strokeWidth = w * 0.052f,
                            cap = StrokeCap.Round
                        )
                    }

                    // 6. Golden Crown for EPIC_VICTORY
                    if (crownAlpha.value > 0.02f) {
                        val cAlpha = crownAlpha.value.coerceIn(0f, 1f)
                        val crownGold = Color(0xFFFBBF24).copy(alpha = cAlpha)
                        val crownPath = Path().apply {
                            moveTo(w * 0.36f, h * 0.14f)
                            lineTo(w * 0.38f, h * 0.02f)
                            lineTo(w * 0.45f, h * 0.08f)
                            lineTo(w * 0.50f, h * 0.00f)
                            lineTo(w * 0.55f, h * 0.08f)
                            lineTo(w * 0.62f, h * 0.02f)
                            lineTo(w * 0.64f, h * 0.14f)
                            close()
                        }
                        drawPath(path = crownPath, color = crownGold)
                    }

                    // 7. Eyes, Pupils, Eyebrows & Glasses
                    drawTomatoFace(
                        w = w,
                        h = h,
                        state = state,
                        isBlinking = isBlinking,
                        pupilGlanceX = pupilGlanceX,
                        pupilGlanceY = pupilGlanceY,
                        glassesSlide = glassesSlide.value,
                        fastPulse = fastPulse
                    )
                }
            }
        }

        // 8. State-specific Particles (Confetti, Steam Puffs, Sparkles, Zzz, Dust)
        drawTomatoParticles(
            w = w,
            h = h,
            state = state,
            progress = particleProgress.value,
            floatCycle = floatCycle,
            fastPulse = fastPulse
        )
    }
}

private fun DrawScope.drawTomatoHands(
    w: Float,
    h: Float,
    state: TomatoState,
    fastPulse: Float,
    bodyShadow: Color
) {
    val armColor = Color(0xFFD63B2F)
    val handColor = Color(0xFFFF7A70)
    val strokeW = w * 0.055f

    when (state) {
        TomatoState.CELEBRATE_CLAP -> {
            // Rapid 4x clapping in front of body
            val clapOffset = sin(fastPulse * PI.toFloat() * 2f) * (w * 0.09f)
            drawLine(
                color = armColor,
                start = Offset(w * 0.17f, h * 0.52f),
                end = Offset(w * 0.41f + clapOffset, h * 0.56f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawCircle(handColor, radius = w * 0.052f, center = Offset(w * 0.42f + clapOffset, h * 0.56f))

            drawLine(
                color = armColor,
                start = Offset(w * 0.83f, h * 0.52f),
                end = Offset(w * 0.59f - clapOffset, h * 0.56f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawCircle(handColor, radius = w * 0.052f, center = Offset(w * 0.58f - clapOffset, h * 0.56f))
        }

        TomatoState.THINKING_AI -> {
            // Left arm relaxed, right hand rubbing chin
            drawLine(
                color = armColor,
                start = Offset(w * 0.16f, h * 0.52f),
                end = Offset(w * 0.12f, h * 0.63f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawCircle(handColor, radius = w * 0.045f, center = Offset(w * 0.12f, h * 0.63f))

            val chinRub = sin(fastPulse * PI.toFloat()) * (w * 0.025f)
            drawLine(
                color = armColor,
                start = Offset(w * 0.82f, h * 0.54f),
                end = Offset(w * 0.54f + chinRub, h * 0.62f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawCircle(handColor, radius = w * 0.048f, center = Offset(w * 0.53f + chinRub, h * 0.62f))
        }

        TomatoState.EPIC_VICTORY, TomatoState.HYPED_FIRE -> {
            // Both arms raised high in triumph!
            val bounce = fastPulse * (h * 0.04f)
            drawLine(
                color = armColor,
                start = Offset(w * 0.17f, h * 0.48f),
                end = Offset(w * 0.08f, h * 0.28f - bounce),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawCircle(handColor, radius = w * 0.048f, center = Offset(w * 0.08f, h * 0.28f - bounce))

            drawLine(
                color = armColor,
                start = Offset(w * 0.83f, h * 0.48f),
                end = Offset(w * 0.92f, h * 0.28f - bounce),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawCircle(handColor, radius = w * 0.048f, center = Offset(w * 0.92f, h * 0.28f - bounce))
        }

        else -> {
            // Cute resting little arms
            drawLine(
                color = bodyShadow,
                start = Offset(w * 0.15f, h * 0.50f),
                end = Offset(w * 0.09f, h * 0.60f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawCircle(handColor, radius = w * 0.042f, center = Offset(w * 0.09f, h * 0.60f))

            drawLine(
                color = bodyShadow,
                start = Offset(w * 0.85f, h * 0.50f),
                end = Offset(w * 0.91f, h * 0.60f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawCircle(handColor, radius = w * 0.042f, center = Offset(w * 0.91f, h * 0.60f))
        }
    }
}

private fun DrawScope.drawTomatoFace(
    w: Float,
    h: Float,
    state: TomatoState,
    isBlinking: Boolean,
    pupilGlanceX: Float,
    pupilGlanceY: Float,
    glassesSlide: Float,
    fastPulse: Float
) {
    val inkColor = Color(0xFF1E1414)
    val leftEye = Offset(w * 0.37f, h * 0.46f)
    val rightEye = Offset(w * 0.63f, h * 0.46f)
    val eyeR = w * 0.050f

    // Rosy cheeks
    val cheekColor = Color(0xFFFF9E99).copy(alpha = 0.6f)
    drawOval(cheekColor, topLeft = Offset(w * 0.24f, h * 0.50f), size = Size(w * 0.10f, h * 0.055f))
    drawOval(cheekColor, topLeft = Offset(w * 0.66f, h * 0.50f), size = Size(w * 0.10f, h * 0.055f))

    // Eyes
    when {
        isBlinking -> {
            drawLine(inkColor, Offset(w * 0.32f, h * 0.46f), Offset(w * 0.42f, h * 0.46f), strokeWidth = w * 0.04f, cap = StrokeCap.Round)
            drawLine(inkColor, Offset(w * 0.58f, h * 0.46f), Offset(w * 0.68f, h * 0.46f), strokeWidth = w * 0.04f, cap = StrokeCap.Round)
        }

        state == TomatoState.CELEBRATE_CLAP || state == TomatoState.EPIC_VICTORY -> {
            // Happy arc eyes ^ ^
            drawArc(
                color = inkColor,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(w * 0.31f, h * 0.41f),
                size = Size(w * 0.12f, h * 0.10f),
                style = Stroke(width = w * 0.042f, cap = StrokeCap.Round)
            )
            drawArc(
                color = inkColor,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(w * 0.57f, h * 0.41f),
                size = Size(w * 0.12f, h * 0.10f),
                style = Stroke(width = w * 0.042f, cap = StrokeCap.Round)
            )
        }

        state == TomatoState.HYPED_FIRE -> {
            // Glowing star eyes!
            val starColor = Color(0xFFFDE047)
            drawStarEye(leftEye, eyeR * 1.45f, starColor)
            drawStarEye(rightEye, eyeR * 1.45f, starColor)
        }

        state == TomatoState.SLEEPY_DOZE -> {
            // Heavy half-closed eyelids
            drawCircle(inkColor, radius = eyeR, center = leftEye)
            drawCircle(inkColor, radius = eyeR, center = rightEye)
            drawRect(
                color = Color(0xFFE5483B),
                topLeft = Offset(w * 0.30f, h * 0.40f),
                size = Size(w * 0.14f, h * 0.065f)
            )
            drawRect(
                color = Color(0xFFE5483B),
                topLeft = Offset(w * 0.56f, h * 0.40f),
                size = Size(w * 0.14f, h * 0.065f)
            )
            drawLine(inkColor, Offset(w * 0.31f, h * 0.465f), Offset(w * 0.43f, h * 0.465f), strokeWidth = w * 0.036f, cap = StrokeCap.Round)
            drawLine(inkColor, Offset(w * 0.57f, h * 0.465f), Offset(w * 0.69f, h * 0.465f), strokeWidth = w * 0.036f, cap = StrokeCap.Round)
        }

        else -> {
            val lookX = when (state) {
                TomatoState.THINKING_AI -> -eyeR * 0.45f
                else -> pupilGlanceX
            }
            val lookY = when (state) {
                TomatoState.THINKING_AI -> -eyeR * 0.45f
                else -> pupilGlanceY
            }
            drawCircle(inkColor, radius = eyeR, center = leftEye)
            drawCircle(inkColor, radius = eyeR, center = rightEye)
            drawCircle(Color.White, radius = eyeR * 0.40f, center = Offset(leftEye.x + lookX - eyeR * 0.22f, leftEye.y + lookY - eyeR * 0.22f))
            drawCircle(Color.White, radius = eyeR * 0.40f, center = Offset(rightEye.x + lookX - eyeR * 0.22f, rightEye.y + lookY - eyeR * 0.22f))

            if (state == TomatoState.SAD_MELT) {
                // Glossy teary drops
                drawCircle(Color(0xFF60A5FA).copy(alpha = 0.85f), radius = w * 0.028f, center = Offset(w * 0.35f, h * 0.53f + fastPulse * 3f))
                drawCircle(Color(0xFF60A5FA).copy(alpha = 0.85f), radius = w * 0.028f, center = Offset(w * 0.65f, h * 0.53f + fastPulse * 3f))
            }
        }
    }

    // Eyebrows for FURIOUS_SHAKE / SAD_MELT / THINKING_AI
    when (state) {
        TomatoState.FURIOUS_SHAKE -> {
            // V-shaped angry eyebrows
            drawLine(inkColor, Offset(w * 0.30f, h * 0.36f), Offset(w * 0.44f, h * 0.41f), strokeWidth = w * 0.045f, cap = StrokeCap.Round)
            drawLine(inkColor, Offset(w * 0.70f, h * 0.36f), Offset(w * 0.56f, h * 0.41f), strokeWidth = w * 0.045f, cap = StrokeCap.Round)
        }
        TomatoState.SAD_MELT -> {
            drawLine(inkColor, Offset(w * 0.31f, h * 0.40f), Offset(w * 0.42f, h * 0.37f), strokeWidth = w * 0.032f, cap = StrokeCap.Round)
            drawLine(inkColor, Offset(w * 0.69f, h * 0.40f), Offset(w * 0.58f, h * 0.37f), strokeWidth = w * 0.032f, cap = StrokeCap.Round)
        }
        else -> Unit
    }

    // Cool Focus Glasses for DEEP_FOCUS
    if (glassesSlide > 0.02f) {
        val gOffsetY = (1f - glassesSlide) * (-h * 0.25f)
        val glassColor = Color(0xFF0F172A).copy(alpha = 0.92f * glassesSlide)
        val rimColor = Color(0xFF38BDF8).copy(alpha = glassesSlide)
        drawRoundRect(
            color = glassColor,
            topLeft = Offset(w * 0.26f, h * 0.40f + gOffsetY),
            size = Size(w * 0.21f, h * 0.12f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
        drawRoundRect(
            color = glassColor,
            topLeft = Offset(w * 0.53f, h * 0.40f + gOffsetY),
            size = Size(w * 0.21f, h * 0.12f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
        drawLine(
            color = rimColor,
            start = Offset(w * 0.47f, h * 0.45f + gOffsetY),
            end = Offset(w * 0.53f, h * 0.45f + gOffsetY),
            strokeWidth = w * 0.035f
        )
    }

    // Mouth
    when (state) {
        TomatoState.SQUASH_POKE -> {
            // Surprised 'O' mouth
            drawCircle(
                color = inkColor,
                radius = w * 0.055f,
                center = Offset(w * 0.50f, h * 0.58f),
                style = Stroke(width = w * 0.038f)
            )
        }
        TomatoState.FURIOUS_SHAKE -> {
            // Jagged angry mouth
            val angryMouth = Path().apply {
                moveTo(w * 0.39f, h * 0.59f)
                lineTo(w * 0.44f, h * 0.55f)
                lineTo(w * 0.50f, h * 0.59f)
                lineTo(w * 0.56f, h * 0.55f)
                lineTo(w * 0.61f, h * 0.59f)
            }
            drawPath(angryMouth, color = inkColor, style = Stroke(width = w * 0.04f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        TomatoState.SAD_MELT -> {
            // Sad inverted arc
            drawArc(
                color = inkColor,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(w * 0.41f, h * 0.54f),
                size = Size(w * 0.18f, h * 0.11f),
                style = Stroke(width = w * 0.040f, cap = StrokeCap.Round)
            )
        }
        TomatoState.THINKING_AI -> {
            // Hmm crooked mouth
            drawLine(inkColor, Offset(w * 0.44f, h * 0.57f), Offset(w * 0.56f, h * 0.55f), strokeWidth = w * 0.038f, cap = StrokeCap.Round)
        }
        TomatoState.SLEEPY_DOZE -> {
            drawOval(inkColor, topLeft = Offset(w * 0.47f, h * 0.56f), size = Size(w * 0.06f, h * 0.045f))
        }
        else -> {
            // Happy smile arc
            drawArc(
                color = inkColor,
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(w * 0.41f, h * 0.48f),
                size = Size(w * 0.18f, h * 0.13f),
                style = Stroke(width = w * 0.042f, cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawStarEye(center: Offset, outerR: Float, color: Color) {
    val innerR = outerR * 0.45f
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = (i * 36.0 - 90.0) * PI / 180.0
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color)
}

private fun DrawScope.drawTomatoParticles(
    w: Float,
    h: Float,
    state: TomatoState,
    progress: Float,
    floatCycle: Float,
    fastPulse: Float
) {
    when (state) {
        TomatoState.CELEBRATE_CLAP, TomatoState.EPIC_VICTORY -> {
            val colors = listOf(
                Color(0xFFFBBF24),
                Color(0xFF34D399),
                Color(0xFF60A5FA),
                Color(0xFFF472B6),
                Color(0xFFE05246)
            )
            val alpha = (1f - progress).coerceIn(0f, 1f)
            if (alpha > 0.05f) {
                for (i in 0 until 10) {
                    val angle = (i * 36f) * (PI / 180.0)
                    val dist = w * (0.20f + progress * 0.42f)
                    val px = w * 0.5f + (cos(angle) * dist).toFloat()
                    val py = h * 0.42f + (sin(angle) * dist).toFloat()
                    drawCircle(
                        color = colors[i % colors.size].copy(alpha = alpha),
                        radius = w * 0.032f,
                        center = Offset(px, py)
                    )
                }
            }
        }

        TomatoState.FURIOUS_SHAKE -> {
            // 2 steam puffs rising from the green leaf
            val p1 = (fastPulse)
            val p2 = (1f - fastPulse)
            drawCircle(
                color = Color.White.copy(alpha = 0.65f * (1f - p1)),
                radius = w * (0.045f + p1 * 0.04f),
                center = Offset(w * 0.36f, h * (0.12f - p1 * 0.14f))
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.65f * (1f - p2)),
                radius = w * (0.045f + p2 * 0.04f),
                center = Offset(w * 0.64f, h * (0.12f - p2 * 0.14f))
            )
        }

        TomatoState.THINKING_AI -> {
            // Floating animated thinking dots/sparkles above the green leaf
            val dotColor = Color(0xFF38BDF8)
            for (i in 0 until 3) {
                val phase = sin(floatCycle + i * 1.1f)
                drawCircle(
                    color = dotColor.copy(alpha = 0.65f + phase * 0.35f),
                    radius = w * 0.030f,
                    center = Offset(w * (0.38f + i * 0.12f), h * 0.06f - phase * 4f)
                )
            }
        }

        TomatoState.SLEEPY_DOZE -> {
            // Tiny floating Zzz dots
            val drift = (floatCycle / (2f * PI.toFloat()))
            val zColor = Color(0xFF93C5FD).copy(alpha = (1f - drift).coerceIn(0.15f, 0.9f))
            drawCircle(zColor, radius = w * 0.025f, center = Offset(w * 0.72f + drift * 6f, h * 0.16f - drift * 12f))
            drawCircle(zColor, radius = w * 0.035f, center = Offset(w * 0.80f + drift * 8f, h * 0.09f - drift * 14f))
        }

        TomatoState.SNEAK_HIDE -> {
            // Tiny dust puff left behind
            val alpha = (1f - progress).coerceIn(0f, 1f)
            if (alpha > 0.05f) {
                drawCircle(
                    color = Color.LightGray.copy(alpha = alpha * 0.7f),
                    radius = w * (0.07f + progress * 0.06f),
                    center = Offset(w * 0.35f, h * 0.65f)
                )
            }
        }

        else -> Unit
    }
}
