package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.CoralOnDark
import com.example.ui.theme.SoftBlue
import com.example.ui.theme.SoftBlueOnDark
import com.example.ui.theme.WarmYellow
import com.example.ui.theme.WarmYellowOnDark
import com.example.ui.theme.isKiddoDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Playful storybook splash overlay shown on cold launch while the main page
 * hydrates underneath, then cross-fades & scales smoothly into Home.
 */
@Composable
fun KiddoSplashOverlay(
    onTransitionStart: () -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val dark = isKiddoDarkTheme

    val iconScale = remember { Animatable(0.62f) }
    val iconAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(22f) }
    val taglineAlpha = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    val ambient = rememberInfiniteTransition(label = "splash_ambient")
    val floatPhase by ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_phase"
    )
    val dotWave by ambient.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dot_wave"
    )

    LaunchedEffect(Unit) {
        // Staggered cheerful entrance
        launch {
            iconAlpha.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
        }
        launch {
            iconScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.58f,
                    stiffness = Spring.StiffnessLow * 1.4f
                )
            )
        }
        delay(170L)
        launch {
            titleAlpha.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }
        launch {
            titleOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        delay(150L)
        launch {
            taglineAlpha.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }

        // Brief calm hold while Home loads underneath
        delay(820L)

        // Coordinated smooth exit into the main page
        onTransitionStart()
        val fadeJob = launch {
            exitAlpha.animateTo(0f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
        val scaleJob = launch {
            exitScale.animateTo(1.07f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
        fadeJob.join()
        scaleJob.join()
        onFinished()
    }

    val blueAccent = if (dark) SoftBlueOnDark else SoftBlue
    val yellowAccent = if (dark) WarmYellowOnDark else WarmYellow
    val coralAccent = if (dark) CoralOnDark else CoralAccent

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(colors.background)
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Gentle radial glow & floating storybook dots
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.44f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        blueAccent.copy(alpha = if (dark) 0.14f else 0.13f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.62f
                ),
                center = center,
                radius = size.minDimension * 0.62f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        yellowAccent.copy(alpha = if (dark) 0.08f else 0.18f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.78f, size.height * 0.24f),
                    radius = size.minDimension * 0.36f
                ),
                center = Offset(size.width * 0.78f, size.height * 0.24f),
                radius = size.minDimension * 0.36f
            )

            // Playful floating confetti / stars
            val drift = (floatPhase - 0.5f) * 18.dp.toPx()
            val shapes = listOf(
                Triple(0.16f, 0.22f, yellowAccent.copy(alpha = if (dark) 0.55f else 0.7f)),
                Triple(0.84f, 0.26f, coralAccent.copy(alpha = if (dark) 0.5f else 0.6f)),
                Triple(0.20f, 0.74f, blueAccent.copy(alpha = if (dark) 0.45f else 0.5f)),
                Triple(0.82f, 0.70f, yellowAccent.copy(alpha = if (dark) 0.45f else 0.6f)),
                Triple(0.12f, 0.48f, coralAccent.copy(alpha = if (dark) 0.35f else 0.4f)),
                Triple(0.88f, 0.50f, blueAccent.copy(alpha = if (dark) 0.35f else 0.45f))
            )
            shapes.forEachIndexed { idx, (fx, fy, tint) ->
                val yOffset = if (idx % 2 == 0) drift else -drift
                drawCircle(
                    color = tint,
                    radius = when (idx % 3) {
                        0 -> 10.dp.toPx()
                        1 -> 6.dp.toPx()
                        else -> 8.dp.toPx()
                    },
                    center = Offset(size.width * fx, size.height * fy + yOffset)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            // Hero rounded app icon card with soft halo
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(164.dp)
                    .graphicsLayer {
                        scaleX = iconScale.value
                        scaleY = iconScale.value
                        alpha = iconAlpha.value
                    }
            ) {
                Surface(
                    shape = CircleShape,
                    color = yellowAccent.copy(alpha = if (dark) 0.14f else 0.25f),
                    modifier = Modifier.size(156.dp + (floatPhase * 8).dp)
                ) {}
                Box(
                    modifier = Modifier
                        .size(128.dp)
                        .shadow(
                            elevation = if (dark) 18.dp else 14.dp,
                            shape = RoundedCornerShape(34.dp),
                            ambientColor = blueAccent.copy(alpha = 0.35f),
                            spotColor = blueAccent.copy(alpha = 0.35f)
                        )
                        .clip(RoundedCornerShape(34.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_kiddoflix_icon),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // Playful two-tone brand wordmark
            val wordmark = remember(colors.onBackground, blueAccent, coralAccent) {
                buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.onBackground, fontWeight = FontWeight.ExtraBold)) {
                        append("Kiddo")
                    }
                    withStyle(SpanStyle(color = coralAccent, fontWeight = FontWeight.ExtraBold)) {
                        append("Flix")
                    }
                }
            }
            Text(
                text = wordmark,
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffsetY.value * density
                }
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.welcome_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.graphicsLayer {
                    alpha = taglineAlpha.value
                }
            )

            Spacer(Modifier.height(34.dp))

            // Three gentle bouncing dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { alpha = taglineAlpha.value }
            ) {
                listOf(blueAccent, yellowAccent, coralAccent).forEachIndexed { idx, dotColor ->
                    val dist = kotlin.math.abs(dotWave - idx).coerceAtMost(1f)
                    val lift = (1f - dist) * -8f
                    val scale = 0.85f + (1f - dist) * 0.3f
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .graphicsLayer {
                                translationY = lift * density
                                scaleX = scale
                                scaleY = scale
                            }
                            .background(dotColor, CircleShape)
                    )
                }
            }
        }
    }
}
