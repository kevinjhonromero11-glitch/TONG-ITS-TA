package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.R
import com.example.game.model.Card
import com.example.game.model.Meld
import com.example.ui.theme.ActionGold
import com.example.ui.theme.CardBlack
import com.example.ui.theme.CardEdge
import com.example.ui.theme.CardIvory
import com.example.ui.theme.CardRed
import com.example.ui.theme.CardSelectedGlow
import com.example.ui.theme.FeltBright
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.FeltEmerald
import com.example.ui.theme.FeltHighlight
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusWarn
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

fun formatCoinsShort(amount: Long): String {
    val absAmt = abs(amount)
    val sign = if (amount < 0) "-" else ""
    return when {
        absAmt >= 1_000_000L -> {
            val millions = absAmt / 1_000_000.0
            if (millions % 1.0 == 0.0) "$sign${millions.toInt()}M"
            else "$sign${String.format(Locale.US, "%.1f", millions)}M"
        }
        absAmt >= 1_000L -> "$sign${absAmt / 1_000L}K"
        else -> "$sign$absAmt"
    }
}

fun formatCoinsFull(amount: Long): String =
    NumberFormat.getNumberInstance(Locale.US).format(amount)

@Composable
fun BeachFeltBackground(
    modifier: Modifier = Modifier,
    picnicAlpha: Float = 0.20f,
    content: @Composable BoxScope.() -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_beach_picnic_bg)
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(FeltHighlight, FeltEmerald, FeltDeep),
                    radius = 1250f,
                )
            ),
    ) {
        // Filipino family beach picnic background at 15–25% opacity
        AsyncImage(
            model = R.drawable.img_beach_picnic_bg,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(picnicAlpha),
        )
        // Subtle inner felt oval rim
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawOval(
                color = FeltBright.copy(alpha = 0.18f),
                topLeft = Offset(size.width * 0.06f, size.height * 0.14f),
                size = Size(size.width * 0.88f, size.height * 0.62f),
            )
            drawOval(
                color = ActionGold.copy(alpha = 0.18f),
                topLeft = Offset(size.width * 0.06f, size.height * 0.14f),
                size = Size(size.width * 0.88f, size.height * 0.62f),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        content()
    }
}

@Composable
fun PlayingCardView(
    card: Card,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    compact: Boolean = false,
    width: Dp = if (compact) 36.dp else 56.dp,
    height: Dp = if (compact) 52.dp else 80.dp,
    onClick: (() -> Unit)? = null,
) {
    val suitColor = if (card.suit.isRed) CardRed else CardBlack
    val borderColor = if (selected) CardSelectedGlow else CardEdge
    val borderWidth = if (selected) 2.5.dp else 1.dp

    val surfaceModifier = modifier
        .width(width)
        .height(height)
        .shadow(
            elevation = if (selected) 10.dp else 3.dp,
            shape = RoundedCornerShape(if (compact) 6.dp else 9.dp),
            clip = false,
        )
        .clip(RoundedCornerShape(if (compact) 6.dp else 9.dp))
        .background(CardIvory)
        .border(borderWidth, borderColor, RoundedCornerShape(if (compact) 6.dp else 9.dp))
        .semantics { contentDescription = card.accessibilityLabel() }
        .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base }

    Box(modifier = surfaceModifier.padding(if (compact) 2.dp else 4.dp)) {
        // Top-left rank + suit symbol (accessible: symbol + color)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Text(
                text = card.rank.label,
                color = suitColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 11.sp else 14.sp,
                lineHeight = if (compact) 11.sp else 14.sp,
            )
            Text(
                text = card.suit.symbol,
                color = suitColor,
                fontSize = if (compact) 10.sp else 12.sp,
                lineHeight = if (compact) 10.sp else 12.sp,
            )
        }

        // Center large suit symbol
        Text(
            text = card.suit.symbol,
            color = suitColor.copy(alpha = if (compact) 0.9f else 0.85f),
            fontSize = if (compact) 15.sp else 26.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = if (compact) 5.dp else 4.dp),
        )

        if (!compact) {
            Text(
                text = card.rank.label,
                color = suitColor.copy(alpha = 0.72f),
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }
}

@Composable
fun CardBackView(
    modifier: Modifier = Modifier,
    width: Dp = 54.dp,
    height: Dp = 76.dp,
    label: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .shadow(4.dp, RoundedCornerShape(9.dp))
            .clip(RoundedCornerShape(9.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF8C1D20), Color(0xFFB52B27), Color(0xFF6B1416))
                )
            )
            .border(2.dp, ActionGold, RoundedCornerShape(9.dp))
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .border(1.dp, ActionGold.copy(alpha = 0.6f), RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (label != null) {
                Text(
                    text = label,
                    color = CardIvory,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Text(
                    text = "☀",
                    color = ActionGold,
                    fontSize = 20.sp,
                )
            }
        }
    }
}

@Composable
fun FannedHandBar(
    hand: List<Card>,
    selectedCardIds: Set<String>,
    reducedMotion: Boolean,
    onCardClick: (Card) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (hand.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(92.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Hand empty — TONG-ITS!",
                color = ActionGold,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(114.dp)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val cardWidth = 56.dp
        val maxSpan = (maxWidth - cardWidth - 8.dp).coerceAtLeast(100.dp)
        val count = hand.size
        val step = if (count <= 1) 0.dp else (maxSpan / (count - 1)).coerceAtMost(38.dp)
        val totalWidth = cardWidth + step * (count - 1)
        val mid = (count - 1) / 2f

        Box(modifier = Modifier.width(totalWidth).height(114.dp)) {
            hand.forEachIndexed { index, card ->
                val isSelected = card.id in selectedCardIds
                val rel = if (count <= 1) 0f else (index - mid) / mid.coerceAtLeast(1f)
                val targetLift = if (isSelected) (-18).dp else (abs(rel) * 8f).dp
                val liftDp by animateDpAsState(
                    targetValue = targetLift,
                    animationSpec = if (reducedMotion) tween(80) else spring(stiffness = Spring.StiffnessMediumLow),
                    label = "cardLift",
                )
                val targetRot = if (reducedMotion || isSelected) 0f else rel * 9f
                val rot by animateFloatAsState(
                    targetValue = targetRot,
                    animationSpec = if (reducedMotion) tween(80) else spring(stiffness = Spring.StiffnessMediumLow),
                    label = "cardRot",
                )

                PlayingCardView(
                    card = card,
                    selected = isSelected,
                    onClick = { onCardClick(card) },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = step * index, y = liftDp - 8.dp)
                        .zIndex(if (isSelected) 50f else index.toFloat())
                        .graphicsLayer { rotationZ = rot }
                        .testTag("hand_card_${card.id}"),
                )
            }
        }
    }
}

@Composable
fun MeldCluster(
    meld: Meld,
    canSapawHere: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (canSapawHere) CardSelectedGlow else ActionGold.copy(alpha = 0.35f)
    Surface(
        onClick = onClick,
        enabled = canSapawHere,
        color = if (canSapawHere) ActionGold.copy(alpha = 0.22f) else FeltDeep.copy(alpha = 0.38f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(if (canSapawHere) 2.dp else 1.dp, borderColor),
        modifier = modifier.testTag("meld_${meld.id}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy((-14).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            meld.sortedCards().forEach { card ->
                PlayingCardView(card = card, compact = true, width = 30.dp, height = 42.dp)
            }
        }
    }
}

@Composable
fun AvatarBadge(
    avatarKey: String,
    avatarUri: String? = null,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    contentDescription: String = "Player avatar",
) {
    val drawableRes = when (avatarKey) {
        "lola" -> R.drawable.img_avatar_lola
        "ate" -> R.drawable.img_avatar_ate
        else -> R.drawable.img_avatar_kuya
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
    val model: Any = if (!avatarUri.isNullOrBlank()) avatarUri else drawableRes

    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = painterResource(drawableRes),
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(2.dp, ActionGold.copy(alpha = 0.85f), CircleShape),
    )
}

@Composable
fun TurnTimerRing(
    progress: Float,
    isActive: Boolean,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val ringColor = when {
        progress > 0.45f -> StatusOnline
        progress > 0.2f -> StatusWarn
        else -> StatusOffline
    }
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (isActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 3.5.dp.toPx()
                drawArc(
                    color = Color.White.copy(alpha = 0.18f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke),
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

@Composable
fun CoinPill(
    coins: Long,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    prefix: String? = null,
) {
    Surface(
        color = FeltDeep.copy(alpha = 0.82f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, ActionGold.copy(alpha = 0.65f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 3.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.MonetizationOn,
                contentDescription = "Virtual coins",
                tint = ActionGold,
                modifier = Modifier.size(if (compact) 13.dp else 16.dp),
            )
            Text(
                text = (prefix ?: "") + if (compact) formatCoinsShort(coins) else formatCoinsFull(coins),
                color = CardIvory,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun QrInviteCard(
    payload: String,
    roomCode: String,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CardIvory)
            .padding(16.dp),
    ) {
        // Deterministic scannable-style matrix encoding payload hash for visual room card
        Canvas(modifier = Modifier.size(132.dp)) {
            val grid = 15
            val cell = size.width / grid
            val hash = payload.hashCode()

            fun drawFinder(ox: Int, oy: Int) {
                for (r in 0..4) {
                    for (c in 0..4) {
                        val isBorder = r == 0 || r == 4 || c == 0 || c == 4
                        val isCenter = r == 2 && c == 2
                        if (isBorder || isCenter) {
                            drawRect(
                                color = CardBlack,
                                topLeft = Offset((ox + c) * cell, (oy + r) * cell),
                                size = Size(cell, cell),
                            )
                        }
                    }
                }
            }
            drawFinder(0, 0)
            drawFinder(grid - 5, 0)
            drawFinder(0, grid - 5)

            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    val inFinder = (r < 6 && c < 6) || (r < 6 && c >= grid - 6) || (r >= grid - 6 && c < 6)
                    if (!inFinder) {
                        val idx = (r * grid + c) % payload.length.coerceAtLeast(1)
                        val bit = ((payload.getOrElse(idx) { 'T' }.code + hash + r * 31 + c * 17) and 1) == 0
                        if (bit) {
                            drawRect(
                                color = FeltDeep,
                                topLeft = Offset(c * cell, r * cell),
                                size = Size(cell * 0.96f, cell * 0.96f),
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = roomCode,
            color = FeltDeep,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 4.sp,
        )
        Text(
            text = "Share code or scan on local network",
            color = CardBlack.copy(alpha = 0.65f),
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 11.sp,
        )
    }
}
