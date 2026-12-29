package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.ActionGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class CardFxKind(val label: String, val primary: Color, val secondary: Color) {
    DRAW("DRAW", Color(0xFF4FE3FF), Color(0xFFFFFDF9)),
    DISCARD("DISCARD", Color(0xFFFFD166), Color(0xFFFF7A3D)),
    DROP_MELD("MELD!", Color(0xFFFFD95A), Color(0xFF39D98A)),
    SAPAW_FIRE("SAPAW!", Color(0xFFFF5A1F), Color(0xFFFFD166)),
    FIGHT_FIRE("FIGHT!", Color(0xFFFF2E2E), Color(0xFFFFB703)),
    TONGITS_FIRE("TONG-ITS!", Color(0xFFFFC837), Color(0xFFFF3D00)),
}

data class CardFxEvent(
    val id: Long,
    val kind: CardFxKind,
)

/**
 * Displays the user's custom TONGITS TA emblem image with live diagonal shining sheen & optional warm fire glow.
 */
@Composable
fun TongitsTaEmblem(
    size: Dp,
    reducedMotion: Boolean = false,
    showShine: Boolean = true,
    showFireHalo: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_tongits_ta_emblem)
    } else null

    val infiniteTransition = rememberInfiniteTransition(label = "emblemFx")
    val sheenOffset by infiniteTransition.animateFloat(
        initialValue = -1.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sheen",
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val cornerRadius = (size.value * 0.22f).dp

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (!reducedMotion) {
                    scaleX = pulse
                    scaleY = pulse
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Subtle animated golden/fire aura behind the emblem
        if (showFireHalo && !reducedMotion) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = this.size.minDimension * 0.56f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFF9F1C).copy(alpha = 0.55f),
                            Color(0xFFFF3D00).copy(alpha = 0.22f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = r,
                    ),
                    radius = r,
                    center = center,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(14.dp, RoundedCornerShape(cornerRadius))
                .clip(RoundedCornerShape(cornerRadius))
                .border(2.dp, ActionGold.copy(alpha = 0.85f), RoundedCornerShape(cornerRadius)),
        ) {
            AsyncImage(
                model = R.drawable.img_tongits_ta_emblem,
                contentDescription = "TONGITS TA emblem",
                placeholder = previewPainter,
                error = painterResource(R.drawable.img_tongits_ta_emblem),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            // Diagonal shining light sweep
            if (showShine && !reducedMotion) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    val startX = w * sheenOffset
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.08f),
                                Color(0xFFFFF3B0).copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.10f),
                                Color.Transparent,
                            ),
                            start = Offset(startX - w * 0.35f, 0f),
                            end = Offset(startX + w * 0.35f, h),
                        ),
                    )
                }
            }
        }
    }
}

/**
 * Full-overlay fire, ember sparks, shining shockwave ring, and floating badge triggered on every card action.
 */
@Composable
fun CardActionBurstOverlay(
    fxEvent: CardFxEvent?,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    if (fxEvent == null) return

    val progress = remember(fxEvent.id) { Animatable(0f) }
    val particles = remember(fxEvent.id) {
        val rand = Random(fxEvent.id)
        val count = when (fxEvent.kind) {
            CardFxKind.TONGITS_FIRE -> 44
            CardFxKind.FIGHT_FIRE, CardFxKind.SAPAW_FIRE -> 32
            CardFxKind.DROP_MELD -> 24
            CardFxKind.DRAW, CardFxKind.DISCARD -> 12
        }
        List(count) {
            Triple(
                rand.nextDouble(0.0, 2.0 * PI).toFloat(), // angle
                rand.nextDouble(0.45, 1.35).toFloat(), // speed multiplier
                rand.nextDouble(4.0, 12.0).toFloat(), // radius dp-ish
            )
        }
    }

    LaunchedEffect(fxEvent.id) {
        val dur = when (fxEvent.kind) {
            CardFxKind.TONGITS_FIRE -> 1250
            CardFxKind.FIGHT_FIRE, CardFxKind.SAPAW_FIRE -> 900
            CardFxKind.DROP_MELD -> 750
            else -> 460
        }
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = dur, easing = FastOutSlowInEasing))
    }

    val p = progress.value
    if (p >= 1f) return
    val fade = (1f - p).coerceIn(0f, 1f)
    val isFire = fxEvent.kind in setOf(CardFxKind.SAPAW_FIRE, CardFxKind.FIGHT_FIRE, CardFxKind.TONGITS_FIRE)

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (!reducedMotion) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.44f
                val maxRadius = size.minDimension * if (isFire) 0.48f else 0.30f

                // Radiant fire/gold core flash
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            fxEvent.kind.secondary.copy(alpha = fade * (if (isFire) 0.58f else 0.35f)),
                            fxEvent.kind.primary.copy(alpha = fade * 0.38f),
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                        radius = (maxRadius * (0.35f + p * 0.8f)).coerceAtLeast(1f),
                    ),
                    radius = maxRadius * (0.35f + p * 0.8f),
                    center = Offset(cx, cy),
                )

                // Expanding shockwave ring
                drawCircle(
                    color = fxEvent.kind.primary.copy(alpha = fade * 0.85f),
                    radius = maxRadius * p,
                    center = Offset(cx, cy),
                    style = Stroke(width = (8f * fade + 2f).dp.toPx()),
                )

                // Flying sparks & rising fire embers
                particles.forEachIndexed { idx, (angle, speed, baseSize) ->
                    val dist = maxRadius * p * speed
                    val rise = if (isFire) -p * 75.dp.toPx() * (0.5f + speed * 0.4f) else 0f
                    val px = cx + cos(angle) * dist
                    val py = cy + sin(angle) * dist + rise
                    val r = (baseSize * (0.4f + fade * 0.8f)).dp.toPx() * 0.55f
                    val c = when {
                        isFire && idx % 3 == 0 -> Color(0xFFFFF099)
                        isFire && idx % 2 == 0 -> Color(0xFFFF6D00)
                        else -> fxEvent.kind.primary
                    }
                    drawCircle(
                        color = c.copy(alpha = fade),
                        radius = r,
                        center = Offset(px, py),
                    )
                    // Bright white star core on sparkling embers
                    if (idx % 4 == 0) {
                        drawCircle(
                            color = Color.White.copy(alpha = fade * 0.9f),
                            radius = r * 0.45f,
                            center = Offset(px, py),
                        )
                    }
                }
            }
        }

        // Bold floating badge for impactful card actions
        if (fxEvent.kind != CardFxKind.DRAW && fxEvent.kind != CardFxKind.DISCARD) {
            Surface(
                color = fxEvent.kind.primary.copy(alpha = 0.92f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .offset(y = (-42 - p * 38).dp)
                    .alpha(fade)
                    .graphicsLayer {
                        val s = 0.78f + sin(PI * p.coerceIn(0f, 0.85f)).toFloat() * 0.32f
                        scaleX = s
                        scaleY = s
                    },
            ) {
                Text(
                    text = if (isFire) "🔥 ${fxEvent.kind.label} 🔥" else "✨ ${fxEvent.kind.label} ✨",
                    color = Color(0xFF1A0F00),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/**
 * Reusable diagonal shine modifier overlay for pot pills, active buttons, or golden cards.
 */
@Composable
fun ShiningSweepOverlay(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    color: Color = Color(0xFFFFF3B0),
) {
    if (reducedMotion) return
    val transition = rememberInfiniteTransition(label = "shineOverlay")
    val xFrac by transition.animateFloat(
        initialValue = -0.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "xFrac",
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sx = w * xFrac
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, color.copy(alpha = 0.28f), Color.Transparent),
                start = Offset(sx - w * 0.25f, 0f),
                end = Offset(sx + w * 0.25f, h),
            )
        )
    }
}
