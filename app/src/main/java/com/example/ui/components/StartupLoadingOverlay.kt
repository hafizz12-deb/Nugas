package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JejakThemeTokens
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SmoothEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Editorial startup loading overlay featuring orchestrated entrance animations
 * (Nugas emblem, staggered typography, centered expanding accent rule) and a
 * GPU-composited exit fade + subtle outward scale driven by [exitProgress].
 */
@Composable
fun StartupLoadingOverlay(
    exitProgress: Float,
    modifier: Modifier = Modifier,
) {
    val ext = JejakThemeTokens.colors
    val primary = MaterialTheme.colorScheme.primary
    val brass = ext.brass
    val density = LocalDensity.current

    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.86f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleShiftDp = remember { Animatable(14f) }
    val accentReveal = remember { Animatable(0f) }
    val captionAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch {
                logoAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                )
            }
            launch {
                logoScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessLow,
                    ),
                )
            }
            launch {
                delay(140L)
                launch {
                    titleAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                    )
                }
                launch {
                    titleShiftDp.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 420, easing = SmoothEaseOut),
                    )
                }
            }
            launch {
                delay(260L)
                accentReveal.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 520, easing = SmoothEaseOut),
                )
            }
            launch {
                delay(380L)
                captionAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "startupPulse")
    val ruleShimmer by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "accentShimmer",
    )
    val haloBreath by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "haloBreath",
    )

    val overlayAlpha = (1f - exitProgress).coerceIn(0f, 1f)
    val foregroundExitScale = 1f + 0.045f * exitProgress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha }
            .then(
                if (exitProgress < 0.85f) {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                } else {
                    Modifier
                },
            )
            .testTag("startup_loading_overlay"),
    ) {
        EditorialBackdrop {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 32.dp, vertical = 28.dp)
                    .graphicsLayer {
                        scaleX = foregroundExitScale
                        scaleY = foregroundExitScale
                    },
            ) {
                // Centered Hero Mark: Emblem + Title + Accent Rule
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier.size(116.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Soft ambient halo behind emblem
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .graphicsLayer {
                                    alpha = logoAlpha.value * 0.65f
                                    scaleX = logoScale.value * haloBreath
                                    scaleY = logoScale.value * haloBreath
                                }
                                .clip(CircleShape)
                                .drawWithCache {
                                    val halo = Brush.radialGradient(
                                        colors = listOf(
                                            brass.copy(alpha = 0.24f),
                                            primary.copy(alpha = 0.10f),
                                            Color.Transparent,
                                        ),
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = (size.minDimension / 2f).coerceAtLeast(1f),
                                    )
                                    onDrawBehind {
                                        drawCircle(brush = halo)
                                    }
                                },
                        )

                        // Nugas Emblem Frame (White silhouette pen on warm terracotta orange)
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .graphicsLayer {
                                    alpha = logoAlpha.value
                                    scaleX = logoScale.value
                                    scaleY = logoScale.value
                                }
                                .clip(RoundedCornerShape(22.dp))
                                .border(
                                    width = 1.dp,
                                    color = brass.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(22.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.nugas_pen_icon_fg),
                                contentDescription = stringResource(id = R.string.startup_logo_desc),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Editorial Brand Typography
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.graphicsLayer {
                            alpha = titleAlpha.value
                            translationY = with(density) { titleShiftDp.value.dp.toPx() }
                        },
                    ) {
                        Text(
                            text = stringResource(id = R.string.app_name),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        MonoEyebrow(
                            text = stringResource(id = R.string.startup_eyebrow),
                            color = brass,
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Centered Expanding Accent Rule + Soft Shimmer
                    Box(
                        modifier = Modifier
                            .width(156.dp)
                            .height(3.dp)
                            .graphicsLayer {
                                alpha = accentReveal.value
                                scaleX = accentReveal.value
                                transformOrigin = TransformOrigin.Center
                            }
                            .clip(CircleShape)
                            .background(ext.hairline.copy(alpha = 0.45f))
                            .drawWithCache {
                                val baseBrush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        primary.copy(alpha = 0.85f),
                                        brass,
                                        primary.copy(alpha = 0.85f),
                                        Color.Transparent,
                                    ),
                                )
                                onDrawBehind {
                                    drawRect(brush = baseBrush)

                                    val highlightCenter = size.width * ruleShimmer
                                    val highlightSpan = size.width * 0.28f
                                    val shimmerBrush = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.6f),
                                            Color.Transparent,
                                        ),
                                        startX = highlightCenter - highlightSpan,
                                        endX = highlightCenter + highlightSpan,
                                    )
                                    drawRect(brush = shimmerBrush)
                                }
                            },
                    )
                }

                // Subtle Bottom Status Caption
                Text(
                    text = stringResource(id = R.string.startup_status),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                        .graphicsLayer {
                            alpha = captionAlpha.value * (1f - exitProgress).coerceIn(0f, 1f)
                        },
                )
            }
        }
    }
}
