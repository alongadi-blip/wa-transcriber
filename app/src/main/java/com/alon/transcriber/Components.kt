package com.alon.transcriber

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Soft colour blobs drifting slowly behind the whole app. Only the draw phase re-runs per frame. */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val base = MaterialTheme.colorScheme.background
    val t = rememberInfiniteTransition(label = "aurora")
    val phase = t.animateFloat(
        0f, 1f, infiniteRepeatable(tween(18000, easing = LinearEasing)), label = "phase"
    )
    val alpha = if (dark) 0.20f else 0.28f
    Canvas(modifier.fillMaxSize()) {
        drawRect(base)
        val w = size.width
        val h = size.height
        val a = (phase.value * 2 * PI).toFloat()
        fun blob(color: Color, cx: Float, cy: Float, r: Float) {
            val c = Offset(cx, cy)
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center = c, radius = r),
                radius = r, center = c
            )
        }
        blob(Emerald, w * (0.15f + 0.15f * cos(a)), h * (0.12f + 0.06f * sin(a)), w * 0.95f)
        blob(Sky, w * (0.90f + 0.10f * sin(a)), h * (0.45f + 0.10f * cos(a)), w * 0.80f)
        blob(Violet, w * (0.30f + 0.15f * sin(a + 1f)), h * (0.92f + 0.05f * cos(a)), w * 0.85f)
    }
}

/** Fades + slides content in once, the first time it is composed. */
@Composable
fun Appear(delayMs: Int = 0, content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn(tween(500, delayMs)) +
            slideInVertically(tween(550, delayMs, easing = FastOutSlowInEasing)) { it / 5 } +
            scaleIn(tween(550, delayMs, easing = FastOutSlowInEasing), initialScale = 0.96f)
    ) { content() }
}

/** Frosted card that lets the aurora glow through. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(28.dp),
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) {
    val dark = isSystemInDarkTheme()
    Surface(
        shape = shape,
        color = color.copy(alpha = if (dark) 0.78f else 0.86f),
        border = BorderStroke(1.dp, if (dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .shadow(18.dp, shape, ambientColor = Teal.copy(alpha = 0.18f), spotColor = Teal.copy(alpha = 0.22f))
    ) { content() }
}

/** Chat bubble: rounded with one tight corner as the "tail" (bottom-left in RTL). */
@Composable
fun Bubble(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomEnd = 26.dp, bottomStart = 8.dp),
        color = color
    ) {
        Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 18.dp)) { content() }
    }
}

/** Shrinks slightly while pressed — gives every button a tactile, springy feel. */
@Composable
private fun pressScale(src: MutableInteractionSource): Float {
    val pressed by src.collectIsPressedAsState()
    return animateFloatAsState(
        if (pressed) 0.95f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press"
    ).value
}

/** Primary action: brand gradient fill with a coloured glow. */
@Composable
fun GradientButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val scale = pressScale(src)
    val shape = RoundedCornerShape(20.dp)
    val fill = if (enabled) BrandGradient else SolidColor(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        interactionSource = src,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent, contentColor = Color.White,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        ),
        contentPadding = PaddingValues(horizontal = 18.dp),
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (enabled) 12.dp else 0.dp, shape, ambientColor = Teal, spotColor = Teal)
            .background(fill, shape),
        content = content
    )
}

/** Secondary action: tinted glass with a primary-coloured outline. */
@Composable
fun SoftButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val scale = pressScale(src)
    val primary = MaterialTheme.colorScheme.primary
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        interactionSource = src,
        border = BorderStroke(1.5.dp, if (enabled) primary.copy(alpha = 0.55f) else primary.copy(alpha = 0.15f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
            contentColor = primary
        ),
        contentPadding = PaddingValues(horizontal = 18.dp),
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        content = content
    )
}

/** Small round gradient badge with an icon (logo, avatars). */
@Composable
fun GradientBadge(icon: ImageVector = Icons.Rounded.GraphicEq, size: Dp = 36.dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .shadow(8.dp, CircleShape, ambientColor = Teal, spotColor = Teal)
            .background(BrandGradient, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
    }
}

/** Big breathing orb with ripples radiating out — the hero of the empty screen. */
@Composable
fun HeroOrb(icon: ImageVector, orb: Dp = 120.dp) {
    val t = rememberInfiniteTransition(label = "orb")
    val ring = t.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "ring"
    )
    val breathe = t.animateFloat(
        0.95f, 1.05f, infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe"
    )
    Box(Modifier.size(orb * 1.9f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val r0 = orb.toPx() / 2
            for (k in 0 until 3) {
                val p = (ring.value + k / 3f) % 1f
                drawCircle(Teal.copy(alpha = (1f - p) * 0.22f), radius = r0 * (1f + p * 0.85f))
            }
        }
        Box(
            Modifier
                .size(orb)
                .graphicsLayer { scaleX = breathe.value; scaleY = breathe.value }
                .shadow(28.dp, CircleShape, ambientColor = Teal, spotColor = Teal)
                .background(BrandGradient, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(orb * 0.45f))
        }
    }
}

/** Gradient voice-wave bars. Active = lively bounce while transcribing; idle = gentle sway. */
@Composable
fun Waveform(active: Boolean, modifier: Modifier = Modifier, bars: Int = 18, barWidth: Dp = 6.dp, spacing: Dp = 5.dp) {
    val heights = remember(bars) { List(bars) { 0.3f + Random.nextFloat() * 0.7f } }
    val phase = rememberInfiniteTransition(label = "wave").animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(if (active) 1000 else 2600, easing = LinearEasing)),
        label = "phase"
    )
    Canvas(modifier.width(barWidth * bars + spacing * (bars - 1))) {
        val bw = barWidth.toPx()
        val gap = spacing.toPx()
        val brush = Brush.horizontalGradient(BrandColors)
        heights.forEachIndexed { i, h ->
            val s = abs(sin(2 * PI * (phase.value + i * 0.07)).toFloat())
            val k = if (active) 0.3f + 0.7f * s else 0.75f + 0.25f * s
            val barH = size.height * h * k
            drawRoundRect(
                brush = brush,
                topLeft = Offset(i * (bw + gap), (size.height - barH) / 2),
                size = Size(bw, barH),
                cornerRadius = CornerRadius(bw / 2)
            )
        }
    }
}

/** Skeleton line with a light sweep moving across it. */
@Composable
fun ShimmerLine(fraction: Float, sweep: State<Float>) {
    val base = MaterialTheme.colorScheme.surfaceVariant
    val hi = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    Box(
        Modifier
            .fillMaxWidth(fraction)
            .height(14.dp)
            .clip(RoundedCornerShape(7.dp))
            .drawBehind {
                val w = size.width
                val x = sweep.value * w
                drawRect(base)
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, hi, Color.Transparent),
                        start = Offset(x - w * 0.4f, 0f), end = Offset(x, 0f)
                    )
                )
            }
    )
}

/** Small rounded label with an optional icon, used for duration / date / language. */
@Composable
fun MetaChip(text: String, icon: ImageVector? = null) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
        contentColor = MaterialTheme.colorScheme.primary
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
            }
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}
