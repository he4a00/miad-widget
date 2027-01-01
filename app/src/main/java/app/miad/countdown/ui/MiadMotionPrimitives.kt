package app.miad.countdown.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Quiet Editorial Luxury — Shared Motion & Specular Glass Primitives.
 * Provides tactile spring press physics, rolling animated numbers, specular glass cards,
 * scroll-reactive frosted headers, and low-power ambient breathing auras.
 */

fun Modifier.miadPressable(
    enabled: Boolean = true,
    scaleDown: Float = 0.965f,
    hapticType: HapticFeedbackType? = HapticFeedbackType.TextHandleMove,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) scaleDown else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "miad_press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled
        ) {
            if (hapticType != null) {
                haptic.performHapticFeedback(hapticType)
            }
            onClick()
        }
}

/**
 * Specular frosted glass card with crisp 1dp vertical specular top-edge highlight.
 */
@Composable
fun MiadGlassCard(
    isLight: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    accentBorder: Color? = null,
    contentPaddingHorizontal: Dp = 18.dp,
    contentPaddingVertical: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val surfaceColor = if (isLight) Color.White.copy(alpha = 0.62f) else Color(0xFF0E131F).copy(alpha = 0.54f)
    val topEdge = accentBorder?.copy(alpha = 0.55f)
        ?: if (isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f)
    val bottomEdge = accentBorder?.copy(alpha = 0.20f)
        ?: if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.06f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surfaceColor)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(topEdge, bottomEdge)),
                shape = shape
            )
            .padding(horizontal = contentPaddingHorizontal, vertical = contentPaddingVertical),
        content = content
    )
}

/**
 * Smooth rolling vertical number ticker for Hero countdowns, temperatures, prayer timers & tasbih.
 */
@Composable
fun AnimatedNumberText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    maxLines: Int = 1
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(animationSpec = tween(220)) { h -> h / 3 } + fadeIn(tween(220)))
                .togetherWith(
                    slideOutVertically(animationSpec = tween(180)) { h -> -h / 3 } + fadeOut(tween(180))
                )
                .using(SizeTransform(clip = false))
        },
        modifier = modifier,
        label = "miad_number_ticker"
    ) { value ->
        Text(
            text = value,
            style = style,
            color = color,
            textAlign = textAlign,
            maxLines = maxLines
        )
    }
}

/**
 * Scroll-reactive frosted top header bar that smoothly fades in a translucent backdrop
 * and hairline divider once the user scrolls past the hero.
 */
@Composable
fun MiadScrollAwareHeader(
    isScrolled: Boolean,
    isLight: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bgAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 0.90f else 0f,
        animationSpec = tween(220),
        label = "header_scrim_alpha"
    )
    val scrimColor = if (isLight) {
        Color(0xFFF6F4EF).copy(alpha = bgAlpha)
    } else {
        Color(0xFF0A0E18).copy(alpha = bgAlpha)
    }
    val dividerColor = if (isLight) {
        Color.Black.copy(alpha = if (isScrolled) 0.08f else 0f)
    } else {
        Color.White.copy(alpha = if (isScrolled) 0.10f else 0f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(scrimColor)
    ) {
        content()
        AnimatedVisibility(
            visible = isScrolled,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180))
        ) {
            HorizontalDivider(thickness = 0.8.dp, color = dividerColor)
        }
    }
}

/**
 * Calm, low-power sinusoidal breathing glow behind hero numbers or active prayer cards.
 */
@Composable
fun AmbientBreathingAura(
    color: Color,
    modifier: Modifier = Modifier,
    minAlpha: Float = 0.08f,
    maxAlpha: Float = 0.20f,
    durationMs: Int = 3800
) {
    val transition = rememberInfiniteTransition(label = "ambient_aura")
    val alpha by transition.animateFloat(
        initialValue = minAlpha,
        targetValue = maxAlpha,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient_aura_alpha"
    )
    Canvas(modifier = modifier) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    color.copy(alpha = alpha),
                    color.copy(alpha = alpha * 0.35f),
                    Color.Transparent
                ),
                center = center,
                radius = size.minDimension / 2f
            )
        )
    }
}
