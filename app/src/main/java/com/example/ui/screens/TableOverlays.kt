package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.game.model.GameState
import com.example.game.model.WinReason
import com.example.ui.components.AvatarBadge
import com.example.ui.components.PlayingCardView
import com.example.ui.components.formatCoinsShort
import com.example.ui.theme.ActionGold
import com.example.ui.theme.CardIvory
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.FeltEmerald
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline

@Composable
fun FirstThreeOverlay(
    state: GameState,
    onDealRound: () -> Unit,
    onReRoll: () -> Unit,
    onExit: () -> Unit,
) {
    val result = state.firstThreeResult ?: return

    Surface(
        color = FeltDeep.copy(alpha = 0.94f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(2.dp, ActionGold),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "FIRST THREE",
                style = MaterialTheme.typography.headlineMedium,
                color = ActionGold,
            )
            Text(
                text = "Highest card wins 1st turn (Aces high). Taya stakes assigned per seat!",
                style = MaterialTheme.typography.bodyMedium,
                color = CardIvory.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )

            if (result.tieBreakSummary != null) {
                Surface(
                    color = ActionGold.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ActionGold),
                ) {
                    Text(
                        text = result.tieBreakSummary,
                        color = ActionGold,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            result.draws.forEach { draw ->
                val seat = state.seats.first { it.seatIndex == draw.seatIndex }
                val isWinner = draw.seatIndex == result.winningSeatIndex
                val orderPos = result.turnOrder.indexOf(draw.seatIndex) + 1
                Surface(
                    color = if (isWinner) FeltEmerald.copy(alpha = 0.8f) else FeltDeep,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(if (isWinner) 1.5.dp else 1.dp, if (isWinner) ActionGold else CardIvory.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AvatarBadge(avatarKey = seat.avatarKey, avatarUri = seat.avatarUrl, size = 36.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${seat.displayName} ${if (isWinner) "★" else ""}",
                                color = if (isWinner) ActionGold else CardIvory,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = "Turn #$orderPos • Taya ${formatCoinsShort(seat.tayaStake)}",
                                color = CardIvory.copy(alpha = 0.72f),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            draw.cards.forEach { card ->
                                PlayingCardView(
                                    card = card,
                                    compact = true,
                                    selected = card.id == draw.highestCard.id,
                                    width = 34.dp,
                                    height = 48.dp,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onReRoll,
                    modifier = Modifier.weight(1f).height(48.dp),
                    border = BorderStroke(1.dp, CardIvory.copy(alpha = 0.4f)),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = CardIvory, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Redraw", color = CardIvory)
                }
                Button(
                    onClick = onDealRound,
                    colors = ButtonDefaults.buttonColors(containerColor = ActionGold, contentColor = FeltDeep),
                    modifier = Modifier
                        .weight(1.5f)
                        .height(48.dp)
                        .testTag("start_round_button"),
                ) {
                    Text("Deal Round", fontWeight = FontWeight.Bold)
                }
            }

            TextButton(onClick = onExit, modifier = Modifier.height(48.dp)) {
                Text("Back to Lobby", color = CardIvory.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
fun RoundOverOverlay(
    state: GameState,
    onPlayAgain: () -> Unit,
    onBackToLobby: () -> Unit,
) {
    val settlement = state.settlement ?: return
    val humanWon = settlement.winnerSeatIndex == 0

    Surface(
        color = FeltDeep.copy(alpha = 0.95f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(2.dp, if (humanWon) ActionGold else StatusOffline.copy(alpha = 0.8f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = if (humanWon) ActionGold else CardIvory.copy(alpha = 0.6f),
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = when {
                    settlement.winReason == WinReason.TONGITS && humanWon -> "TONG-ITS! YOU WIN!"
                    humanWon -> "${settlement.winReason.label}!"
                    else -> "ROUND COMPLETE"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = if (humanWon) ActionGold else CardIvory,
                textAlign = TextAlign.Center,
            )
            Text(
                text = settlement.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = CardIvory.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )

            HorizontalDivider(color = CardIvory.copy(alpha = 0.16f))

            state.seats.forEach { seat ->
                val delta = settlement.coinDeltas[seat.seatIndex] ?: 0L
                val pts = settlement.remainingPointsBySeat[seat.seatIndex] ?: 0
                val isWinner = seat.seatIndex == settlement.winnerSeatIndex
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarBadge(avatarKey = seat.avatarKey, avatarUri = seat.avatarUrl, size = 34.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "${seat.displayName} ${if (isWinner) "★" else ""}",
                                color = if (isWinner) ActionGold else CardIvory,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = "$pts pts left • Taya ${formatCoinsShort(seat.tayaStake)}",
                                color = CardIvory.copy(alpha = 0.65f),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    Text(
                        text = (if (delta >= 0) "+" else "") + formatCoinsShort(delta),
                        color = if (delta >= 0) StatusOnline else StatusOffline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onBackToLobby,
                    modifier = Modifier.weight(1f).height(48.dp),
                    border = BorderStroke(1.dp, CardIvory.copy(alpha = 0.4f)),
                ) {
                    Text("Lobby", color = CardIvory)
                }
                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = ActionGold, contentColor = FeltDeep),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("play_again_button"),
                ) {
                    Text("Play Again", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun TableMenuDialog(
    reducedMotion: Boolean,
    soundEnabled: Boolean,
    onToggleReducedMotion: (Boolean) -> Unit,
    onToggleSoundEnabled: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onLeaveTable: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FeltDeep,
        titleContentColor = ActionGold,
        textContentColor = CardIvory,
        title = { Text("Table Menu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "• Draw from Stock or Discard (if discard forms a meld)\n• Tap 3+ cards & press DROP to meld a set or run\n• Tap SAPAW or an open meld to attach matching cards\n• Double-tap a selected card to Discard\n• Call FIGHT before drawing when holding a meld or ≤15 pts",
                    style = MaterialTheme.typography.bodyMedium,
                )
                HorizontalDivider(color = CardIvory.copy(alpha = 0.2f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Card Audio Effects", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = soundEnabled, onCheckedChange = onToggleSoundEnabled)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Reduced Motion", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = reducedMotion, onCheckedChange = onToggleReducedMotion)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = ActionGold, contentColor = FeltDeep),
            ) {
                Text("Resume")
            }
        },
        dismissButton = {
            TextButton(onClick = onLeaveTable) {
                Text("Leave Table", color = StatusOffline)
            }
        },
    )
}
