package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.engine.MeldValidator
import com.example.game.engine.TongitsEngine
import com.example.game.model.GamePhase
import com.example.game.model.GameState
import com.example.game.model.PlayerSeat
import com.example.game.model.TurnSubPhase
import com.example.ui.components.AvatarBadge
import com.example.ui.components.BeachFeltBackground
import com.example.ui.components.CardActionBurstOverlay
import com.example.ui.components.CardBackView
import com.example.ui.components.CardFxEvent
import com.example.ui.components.CoinPill
import com.example.ui.components.FannedHandBar
import com.example.ui.components.MeldCluster
import com.example.ui.components.PlayingCardView
import com.example.ui.components.ShiningSweepOverlay
import com.example.ui.components.TongitsTaEmblem
import com.example.ui.components.TurnTimerRing
import com.example.ui.components.formatCoinsShort
import com.example.ui.theme.ActionDraw
import com.example.ui.theme.ActionDrop
import com.example.ui.theme.ActionFight
import com.example.ui.theme.ActionGold
import com.example.ui.theme.ActionGroup
import com.example.ui.theme.ActionSapaw
import com.example.ui.theme.CardIvory
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusWarn

@Composable
fun GameTableScreen(
    state: GameState,
    engine: TongitsEngine,
    selectedCardIds: Set<String>,
    reducedMotion: Boolean,
    soundEnabled: Boolean,
    fxEvent: CardFxEvent?,
    onToggleReducedMotion: (Boolean) -> Unit,
    onToggleSoundEnabled: (Boolean) -> Unit,
    onHandCardClick: (com.example.game.model.Card) -> Unit,
    onDrawStock: () -> Unit,
    onDrawDiscard: () -> Unit,
    onDrop: () -> Unit,
    onFight: () -> Unit,
    onSapaw: () -> Unit,
    onSapawOntoMeld: (String) -> Unit,
    onGroup: () -> Unit,
    onSortCycle: () -> Unit,
    onDealAfterFirstThree: () -> Unit,
    onReRollFirstThree: () -> Unit,
    onPlayAgain: () -> Unit,
    onLeaveTable: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }

    BackHandler { showMenu = true }

    val humanSeat = state.seats.firstOrNull { it.isHuman } ?: state.seats.first()
    val opponents = state.seats.filter { it.seatIndex != humanSeat.seatIndex }
    val leftOpponent = opponents.getOrNull(0)
    val rightOpponent = opponents.getOrNull(1)
    val topOpponent = opponents.getOrNull(2)

    val isMyTurn = state.phase == GamePhase.PLAYING && state.activeSeatIndex == humanSeat.seatIndex
    val canFight = engine.canDeclareFight(state, humanSeat.seatIndex)
    val canTakeDiscard = engine.canDrawDiscard(state, humanSeat.seatIndex)
    val myPoints = remember(humanSeat.hand) { MeldValidator.calculatePoints(humanSeat.hand, engine.rules) }
    val timerProgress = state.turnSecondsRemaining.toFloat() / engine.rules.gameplay.turnTimerSeconds.coerceAtLeast(1)

    BeachFeltBackground(picnicAlpha = 0.18f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // === TOP BAR: Menu, table name/stake, central pot capsule, connection indicator ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.testTag("table_menu_button"),
                    ) {
                        Icon(Icons.Filled.Menu, contentDescription = "Table menu", tint = CardIvory)
                    }
                    Column {
                        Text(
                            text = state.tableConfig.tableName,
                            color = CardIvory,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Stake ${formatCoinsShort(state.tableConfig.stakePerPoint)}/pt",
                            color = ActionGold,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                // Central Pot Capsule
                CoinPill(coins = state.potCoins, prefix = "POT ")

                // Connection Status Indicator
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Surface(
                        color = FeltDeep.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, StatusOnline.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Filled.Wifi, contentDescription = "Connection status", tint = StatusOnline, modifier = Modifier.size(12.dp))
                            Text(
                                text = state.roomCode ?: state.connectionStatus.label.take(7),
                                color = CardIvory,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }

            // === TURN INDICATOR UNDER TOP BAR ===
            Surface(
                color = if (isMyTurn) ActionGold.copy(alpha = 0.24f) else FeltDeep.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, if (isMyTurn) ActionGold else CardIvory.copy(alpha = 0.2f)),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isMyTurn) ActionGold else StatusOnline),
                    )
                    Text(
                        text = if (isMyTurn) {
                            if (state.turnSubPhase == TurnSubPhase.MUST_DRAW) "YOUR TURN — Draw or Fight"
                            else "YOUR TURN — Meld, Sapaw or Tap Card to Discard"
                        } else state.lastEventMessage,
                        color = CardIvory,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (state.phase == GamePhase.PLAYING) {
                        Text(
                            text = "${state.turnSecondsRemaining}s",
                            color = if (state.turnSecondsRemaining <= 6) StatusWarn else ActionGold,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Optional 4th player top seat
            if (topOpponent != null) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    OpponentSeatCard(
                        seat = topOpponent,
                        isActive = state.phase == GamePhase.PLAYING && state.activeSeatIndex == topOpponent.seatIndex,
                        timerProgress = timerProgress,
                        compact = true,
                    )
                }
            }

            // === MIDDLE ARENA: Left & Right Opponents + Center Stock/Discard + Melds ===
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Left Opponent
                Box(modifier = Modifier.width(86.dp), contentAlignment = Alignment.CenterStart) {
                    if (leftOpponent != null) {
                        OpponentSeatCard(
                            seat = leftOpponent,
                            isActive = state.phase == GamePhase.PLAYING && state.activeSeatIndex == leftOpponent.seatIndex,
                            timerProgress = timerProgress,
                        )
                    }
                }

                // Center Felt: Stock Pile, Discard Pile, Exposed Melds
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    // Opponent melds on felt
                    val oppMelds = opponents.flatMap { it.melds }
                    if (oppMelds.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        ) {
                            oppMelds.forEach { meld ->
                                val canAttach = isMyTurn &&
                                    state.turnSubPhase == TurnSubPhase.MUST_ACT_OR_DISCARD &&
                                    humanSeat.hand.any { c ->
                                        (selectedCardIds.isEmpty() || c.id in selectedCardIds) &&
                                            MeldValidator.canSapaw(c, meld, engine.rules)
                                    }
                                MeldCluster(
                                    meld = meld,
                                    canSapawHere = canAttach,
                                    onClick = { onSapawOntoMeld(meld.id) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // Center shining TONGITS TA felt medallion above stock/discard
                    TongitsTaEmblem(
                        size = 54.dp,
                        reducedMotion = reducedMotion,
                        showShine = true,
                        showFireHalo = isMyTurn,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )

                    // Stock + Face-up Discard
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CardBackView(
                                width = 60.dp,
                                height = 84.dp,
                                label = "${state.stockPile.size}",
                                onClick = if (isMyTurn && state.turnSubPhase == TurnSubPhase.MUST_DRAW) onDrawStock else null,
                                modifier = Modifier.testTag("stock_pile"),
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text("STOCK", color = CardIvory.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val top = state.topDiscard
                            if (top != null) {
                                PlayingCardView(
                                    card = top,
                                    width = 60.dp,
                                    height = 84.dp,
                                    selected = canTakeDiscard,
                                    onClick = if (canTakeDiscard) onDrawDiscard else null,
                                    modifier = Modifier.testTag("discard_pile"),
                                )
                            } else {
                                Surface(
                                    color = FeltDeep.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, CardIvory.copy(alpha = 0.25f)),
                                    modifier = Modifier.size(width = 60.dp, height = 84.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("—", color = CardIvory.copy(alpha = 0.4f))
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = if (canTakeDiscard) "TAKE!" else "DISCARD",
                                color = if (canTakeDiscard) ActionGold else CardIvory.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }

                    // Local player's own melds on felt
                    if (humanSeat.melds.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        ) {
                            humanSeat.melds.forEach { meld ->
                                val canAttach = isMyTurn &&
                                    state.turnSubPhase == TurnSubPhase.MUST_ACT_OR_DISCARD &&
                                    humanSeat.hand.any { c ->
                                        (selectedCardIds.isEmpty() || c.id in selectedCardIds) &&
                                            MeldValidator.canSapaw(c, meld, engine.rules)
                                    }
                                MeldCluster(
                                    meld = meld,
                                    canSapawHere = canAttach,
                                    onClick = { onSapawOntoMeld(meld.id) },
                                )
                            }
                        }
                    }
                }

                // Right Opponent
                Box(modifier = Modifier.width(86.dp), contentAlignment = Alignment.CenterEnd) {
                    if (rightOpponent != null) {
                        OpponentSeatCard(
                            seat = rightOpponent,
                            isActive = state.phase == GamePhase.PLAYING && state.activeSeatIndex == rightOpponent.seatIndex,
                            timerProgress = timerProgress,
                        )
                    }
                }
            }

            // === ACTION PAD: DROP, DRAW/FIGHT, SAPAW, GROUP + Sort suit ===
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActionPadButton(
                    label = "DROP",
                    color = ActionDrop,
                    enabled = isMyTurn && state.turnSubPhase == TurnSubPhase.MUST_ACT_OR_DISCARD,
                    reducedMotion = reducedMotion,
                    onClick = onDrop,
                    modifier = Modifier.weight(1f).testTag("action_drop"),
                )
                ActionPadButton(
                    label = if (canFight) "FIGHT" else "DRAW",
                    color = if (canFight) ActionFight else ActionDraw,
                    enabled = isMyTurn && state.turnSubPhase == TurnSubPhase.MUST_DRAW,
                    reducedMotion = reducedMotion,
                    onClick = if (canFight) onFight else onDrawStock,
                    modifier = Modifier.weight(1.05f).testTag("action_draw_fight"),
                )
                ActionPadButton(
                    label = "SAPAW",
                    color = ActionSapaw,
                    enabled = isMyTurn && state.turnSubPhase == TurnSubPhase.MUST_ACT_OR_DISCARD,
                    reducedMotion = reducedMotion,
                    onClick = onSapaw,
                    modifier = Modifier.weight(1f).testTag("action_sapaw"),
                )
                ActionPadButton(
                    label = "GROUP",
                    color = ActionGroup,
                    enabled = humanSeat.hand.isNotEmpty(),
                    reducedMotion = reducedMotion,
                    onClick = onGroup,
                    modifier = Modifier.weight(1f).testTag("action_group"),
                )
                // Sort suit utility button (>= 48dp touch target)
                Surface(
                    onClick = onSortCycle,
                    color = FeltDeep.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ActionGold.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("action_sort"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Sort,
                            contentDescription = "Sort hand by suit",
                            tint = ActionGold,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // === FANNED HAND ACROSS BOTTOM ===
            FannedHandBar(
                hand = humanSeat.hand,
                selectedCardIds = selectedCardIds,
                reducedMotion = reducedMotion,
                onCardClick = onHandCardClick,
            )

            // === BOTTOM BAR: Avatar & coins (left), Points tile (right) ===
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TurnTimerRing(progress = timerProgress, isActive = isMyTurn, size = 48.dp) {
                        AvatarBadge(
                            avatarKey = humanSeat.avatarKey,
                            avatarUri = humanSeat.avatarUrl,
                            size = 38.dp,
                            contentDescription = humanSeat.displayName,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "${humanSeat.displayName} • Taya ${formatCoinsShort(humanSeat.tayaStake)}",
                            color = CardIvory,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        CoinPill(coins = humanSeat.coins, compact = true)
                    }
                }

                // Points Tile
                Surface(
                    color = FeltDeep.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, ActionGold),
                    modifier = Modifier.testTag("points_tile"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text("POINTS", color = ActionGold, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp)
                        Text(
                            text = "$myPoints",
                            color = CardIvory,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        // === FIRE, SPARK, SHINING BURST OVERLAY ON CARD ACTIONS ===
        CardActionBurstOverlay(
            fxEvent = fxEvent,
            reducedMotion = reducedMotion,
            modifier = Modifier.fillMaxSize(),
        )

        // === OVERLAYS: First Three / Round Over ===
        AnimatedVisibility(
            visible = state.phase == GamePhase.FIRST_THREE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                FirstThreeOverlay(
                    state = state,
                    onDealRound = onDealAfterFirstThree,
                    onReRoll = onReRollFirstThree,
                    onExit = onLeaveTable,
                )
            }
        }

        AnimatedVisibility(
            visible = state.phase == GamePhase.ROUND_OVER,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center,
            ) {
                RoundOverOverlay(
                    state = state,
                    onPlayAgain = onPlayAgain,
                    onBackToLobby = onLeaveTable,
                )
            }
        }
    }

    if (showMenu) {
        TableMenuDialog(
            reducedMotion = reducedMotion,
            soundEnabled = soundEnabled,
            onToggleReducedMotion = onToggleReducedMotion,
            onToggleSoundEnabled = onToggleSoundEnabled,
            onDismiss = { showMenu = false },
            onLeaveTable = {
                showMenu = false
                onLeaveTable()
            },
        )
    }
}

@Composable
private fun OpponentSeatCard(
    seat: PlayerSeat,
    isActive: Boolean,
    timerProgress: Float,
    compact: Boolean = false,
) {
    Surface(
        color = FeltDeep.copy(alpha = 0.80f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) ActionGold else CardIvory.copy(alpha = 0.22f)),
    ) {
        if (compact) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TurnTimerRing(progress = timerProgress, isActive = isActive, size = 34.dp) {
                    AvatarBadge(avatarKey = seat.avatarKey, size = 28.dp, contentDescription = seat.displayName)
                }
                Column {
                    Text(seat.displayName, color = CardIvory, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    Text("${seat.hand.size} cards • ${formatCoinsShort(seat.tayaStake)}", color = ActionGold, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp)
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            ) {
                TurnTimerRing(progress = timerProgress, isActive = isActive, size = 48.dp) {
                    AvatarBadge(avatarKey = seat.avatarKey, size = 40.dp, contentDescription = seat.displayName)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = seat.displayName,
                    color = CardIvory,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatCoinsShort(seat.coins),
                    color = ActionGold,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    color = if (seat.sapawLockTurns > 0) StatusWarn.copy(alpha = 0.25f) else StatusOnline.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = if (seat.sapawLockTurns > 0) "Locked" else "${seat.hand.size} cards",
                        color = CardIvory,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = "Taya ${formatCoinsShort(seat.tayaStake)}",
                    color = CardIvory.copy(alpha = 0.65f),
                    fontSize = 9.sp,
                )
            }
        }
    }
}

@Composable
private fun ActionPadButton(
    label: String,
    color: Color,
    enabled: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (enabled) color else FeltDeep.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (enabled) Color.White.copy(alpha = 0.45f) else CardIvory.copy(alpha = 0.14f)),
        modifier = modifier.height(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (enabled) {
                ShiningSweepOverlay(
                    reducedMotion = reducedMotion,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Text(
                text = label,
                color = if (enabled) Color.White else CardIvory.copy(alpha = 0.42f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}
