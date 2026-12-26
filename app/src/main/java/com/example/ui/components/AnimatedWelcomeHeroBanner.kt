package com.example.ui.components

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class FloatingAccent(
    val xFraction: Float,
    val yFraction: Float,
    val baseSize: Float,
    val speedMultiplier: Float,
    val phaseOffset: Float,
    val kind: AccentKind
)

private enum class AccentKind {
    STAR,
    SPARKLE,
    NOTE
}

private val HeroFloatingAccents = listOf(
    FloatingAccent(0.11f, 0.24f, 11f, 1f, 0.2f, AccentKind.SPARKLE),
    FloatingAccent(0.24f, 0.16f, 13f, 2f, 1.4f, AccentKind.STAR),
    FloatingAccent(0.39f, 0.15f, 14f, 1f, 2.5f, AccentKind.NOTE),
    FloatingAccent(0.56f, 0.13f, 10f, 2f, 0.9f, AccentKind.SPARKLE),
    FloatingAccent(0.67f, 0.20f, 14f, 1f, 3.8f, AccentKind.NOTE),
    FloatingAccent(0.79f, 0.18f, 13f, 2f, 4.9f, AccentKind.STAR),
    FloatingAccent(0.90f, 0.30f, 10f, 1f, 5.4f, AccentKind.SPARKLE)
)

@Composable
fun WelcomeHeroCard(
    hasVideos: Boolean,
    isWideScreen: Boolean,
    onExploreClick: () -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    // Soft entrance reveal when the Home screen appears
    val entranceProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entranceProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    // Playful tap bounce + star/note burst when kids tap the waving bear & TV mascot
    val tapBounceScale = remember { Animatable(1f) }
    val tapHopY = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(1f) }

    val triggerPlayfulBounce: () -> Unit = {
        scope.launch {
            launch {
                tapBounceScale.snapTo(0.95f)
                tapBounceScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                tapHopY.snapTo(-14f)
                tapHopY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                burstProgress.snapTo(0f)
                burstProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    // Calm, continuous storybook loops
    val infiniteTransition = rememberInfiniteTransition(label = "hero_banner_motion")
    val ambientPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hero_ambient_phase"
    )
    val breathe by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_breathe"
    )
    val shimmer by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hero_shimmer"
    )
    val ctaPulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_cta_pulse"
    )

    val cardCorner = RoundedCornerShape(28.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = entranceProgress.value.coerceIn(0f, 1.05f)
                alpha = entranceProgress.value.coerceIn(0f, 1f)
                translationY = (1f - entranceProgress.value) * 24f
                val s = 0.96f + (0.04f * p)
                scaleX = s
                scaleY = s
            },
        shape = cardCorner,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        if (isWideScreen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedHeroArtwork(
                    ambientPhase = ambientPhase,
                    breathe = breathe,
                    shimmer = shimmer,
                    tapBounceScale = tapBounceScale.value,
                    tapHopY = tapHopY.value,
                    burstProgress = burstProgress.value,
                    onTap = triggerPlayfulBounce,
                    clipShape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
                    showBottomFade = false,
                    modifier = Modifier
                        .weight(1.1f)
                        .height(200.dp)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (hasVideos) "Pick a show to play!" else "Welcome to KiddoFlix!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = "Calm, ad-free videos curated by parents",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    AnimatedHeroCtaButton(
                        label = if (hasVideos) "Browse" else "Add First",
                        pulseScale = ctaPulse,
                        shimmer = shimmer,
                        onClick = if (hasVideos) onExploreClick else onAddClick,
                        horizontalPadding = 22.dp
                    )
                }
            }
        } else {
            Column {
                AnimatedHeroArtwork(
                    ambientPhase = ambientPhase,
                    breathe = breathe,
                    shimmer = shimmer,
                    tapBounceScale = tapBounceScale.value,
                    tapHopY = tapHopY.value,
                    burstProgress = burstProgress.value,
                    onTap = triggerPlayfulBounce,
                    clipShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    showBottomFade = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2.2f)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasVideos) "Pick a show to play!" else "Welcome to KiddoFlix!",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Calm, ad-free videos curated by parents",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    AnimatedHeroCtaButton(
                        label = if (hasVideos) "Browse" else "Add First",
                        pulseScale = ctaPulse,
                        shimmer = shimmer,
                        onClick = if (hasVideos) onExploreClick else onAddClick,
                        horizontalPadding = 20.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedHeroArtwork(
    ambientPhase: Float,
    breathe: Float,
    shimmer: Float,
    tapBounceScale: Float,
    tapHopY: Float,
    burstProgress: Float,
    onTap: () -> Unit,
    clipShape: RoundedCornerShape,
    showBottomFade: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val starColor = colors.secondary
    val notePrimary = colors.primary
    val noteAccent = colors.tertiary
    val surfaceColor = colors.surface
    val glowColor = colors.secondary.copy(alpha = 0.22f)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .clip(clipShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = "Wave at the KiddoFlix mascot",
                onClick = onTap
            )
            .testTag("hero_banner_artwork")
    ) {
        // Gentle breathing Ken Burns pan + subtle cheerful sway + playful tap bounce
        Image(
            painter = painterResource(id = R.drawable.img_hero_welcome),
            contentDescription = "Friendly KiddoFlix TV mascot and bear waving",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val baseScale = 1.055f + (0.04f * breathe)
                    scaleX = baseScale * tapBounceScale
                    scaleY = baseScale * tapBounceScale
                    translationX = sin(ambientPhase) * 9f
                    translationY = (cos(ambientPhase * 1.0f) * 4f) + tapHopY
                    rotationZ = sin(ambientPhase) * 0.65f
                }
        )

        // Storybook overlay: warm sun glow, drifting shimmer, twinkling stars, floating music notes, tap burst
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Soft breathing glow radiating behind the TV mascot
            val glowRadius = w * (0.28f + 0.04f * breathe)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor, Color.Transparent),
                    center = Offset(w * 0.56f, h * 0.44f),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(w * 0.56f, h * 0.44f)
            )

            // 2. Delicate diagonal sunlight shimmer passing slowly across the sky
            val sheenX = w * shimmer
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    start = Offset(sheenX - w * 0.22f, 0f),
                    end = Offset(sheenX + w * 0.22f, h)
                ),
                size = size
            )

            // 3. Staggered floating stars, sparkles & musical notes across the upper sky
            HeroFloatingAccents.forEachIndexed { idx, accent ->
                val wave = ambientPhase * accent.speedMultiplier + accent.phaseOffset
                val cx = w * accent.xFraction + sin(wave) * 7f
                val cy = h * accent.yFraction + cos(wave) * 9f
                val twinkle = 0.45f + 0.55f * ((sin(wave * 1.5f) + 1f) * 0.5f)
                val s = accent.baseSize * (0.86f + 0.22f * twinkle)
                val tint = when {
                    accent.kind == AccentKind.NOTE && idx % 2 == 0 -> noteAccent
                    accent.kind == AccentKind.NOTE -> notePrimary
                    else -> starColor
                }.copy(alpha = 0.35f + 0.6f * twinkle)

                when (accent.kind) {
                    AccentKind.STAR -> {
                        rotate(degrees = sin(wave) * 14f, pivot = Offset(cx, cy)) {
                            drawFourPointStar(Offset(cx, cy), s, tint)
                        }
                    }
                    AccentKind.SPARKLE -> {
                        drawCircle(
                            color = tint,
                            radius = s * 0.35f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = tint.alpha * 0.7f),
                            radius = s * 0.16f,
                            center = Offset(cx, cy)
                        )
                    }
                    AccentKind.NOTE -> {
                        rotate(degrees = sin(wave) * 12f, pivot = Offset(cx, cy)) {
                            drawTinyMusicNote(Offset(cx, cy), s, tint)
                        }
                    }
                }
            }

            // 4. Joyful star/note burst when tapped
            if (burstProgress < 1f) {
                val origin = Offset(w * 0.48f, h * 0.48f)
                val burstAlpha = (1f - burstProgress).coerceIn(0f, 1f)
                val count = 8
                for (i in 0 until count) {
                    val angle = (-PI + (PI * i / (count - 1))).toFloat()
                    val dist = (w * 0.06f) + (w * 0.30f * burstProgress)
                    val bx = origin.x + cos(angle) * dist
                    val by = origin.y + sin(angle) * dist * 0.78f - (burstProgress * 22f)
                    val bSize = 11f * (1f - 0.35f * burstProgress)
                    val bColor = when (i % 3) {
                        0 -> starColor
                        1 -> noteAccent
                        else -> notePrimary
                    }.copy(alpha = burstAlpha)
                    rotate(degrees = burstProgress * 60f * (if (i % 2 == 0) 1f else -1f), pivot = Offset(bx, by)) {
                        if (i % 2 == 0) {
                            drawFourPointStar(Offset(bx, by), bSize, bColor)
                        } else {
                            drawTinyMusicNote(Offset(bx, by), bSize, bColor)
                        }
                    }
                }
            }

            // 5. Soft bottom vignette blending the animated illustration into the card surface
            if (showBottomFade) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, surfaceColor.copy(alpha = 0.22f)),
                        startY = h * 0.78f,
                        endY = h
                    ),
                    topLeft = Offset(0f, h * 0.78f),
                    size = Size(w, h * 0.22f)
                )
            }
        }
    }
}

@Composable
private fun AnimatedHeroCtaButton(
    label: String,
    pulseScale: Float,
    shimmer: Float,
    onClick: () -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = colors.primary,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .clip(RoundedCornerShape(18.dp))
            .drawWithContent {
                drawContent()
                val sheenCenter = size.width * shimmer
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.26f),
                            Color.Transparent
                        ),
                        start = Offset(sheenCenter - size.width * 0.28f, 0f),
                        end = Offset(sheenCenter + size.width * 0.28f, size.height)
                    )
                )
            }
            .testTag("hero_cta_button")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.onPrimary
            )
        }
    }
}

private fun DrawScope.drawFourPointStar(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.34f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawTinyMusicNote(center: Offset, size: Float, color: Color) {
    val headRadius = size * 0.28f
    val headCenter = Offset(center.x - size * 0.14f, center.y + size * 0.28f)
    val stemTop = Offset(headCenter.x + headRadius * 0.85f, center.y - size * 0.45f)
    val stemBottom = Offset(headCenter.x + headRadius * 0.85f, headCenter.y - headRadius * 0.1f)
    val strokeW = (size * 0.16f).coerceAtLeast(2f)

    drawCircle(
        color = color,
        radius = headRadius,
        center = headCenter
    )
    drawLine(
        color = color,
        start = stemBottom,
        end = stemTop,
        strokeWidth = strokeW,
        cap = StrokeCap.Round
    )
    val flag = Path().apply {
        moveTo(stemTop.x, stemTop.y)
        quadraticTo(
            stemTop.x + size * 0.45f,
            stemTop.y + size * 0.12f,
            stemTop.x + size * 0.32f,
            stemTop.y + size * 0.42f
        )
    }
    drawPath(
        path = flag,
        color = color,
        style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )
}
