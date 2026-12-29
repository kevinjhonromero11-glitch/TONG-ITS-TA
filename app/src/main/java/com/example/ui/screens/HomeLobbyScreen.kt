package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GameRoom
import com.example.data.UserProfile
import com.example.game.model.AiDifficulty
import com.example.game.model.TableConfig
import com.example.game.rules.RulesConfig
import com.example.ui.components.AvatarBadge
import com.example.ui.components.BeachFeltBackground
import com.example.ui.components.CoinPill
import com.example.ui.components.TongitsTaEmblem
import com.example.ui.components.formatCoinsShort
import com.example.ui.theme.ActionGold
import com.example.ui.theme.CardIvory
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.FeltEmerald
import com.example.ui.theme.StatusOnline

@Composable
fun HomeLobbyScreen(
    profile: UserProfile,
    rules: RulesConfig,
    rooms: List<GameRoom>,
    onStartPractice: (TableConfig, Long, Int, AiDifficulty) -> Unit,
    onOpenOnlineLobby: () -> Unit,
    onOpenLanLobby: () -> Unit,
    onOpenReferrals: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    var selectedTable by remember { mutableStateOf(rules.tableStakes.first()) }
    var selectedDiff by remember { mutableStateOf(AiDifficulty.MEDIUM) }
    var botCount by remember { mutableIntStateOf(2) }
    val maxBuyInAllowed = selectedTable.maxBuyIn.coerceAtMost(profile.coins.coerceAtLeast(selectedTable.minBuyIn))
    val minBuyInAllowed = selectedTable.minBuyIn.coerceAtMost(maxBuyInAllowed)
    var buyInSlider by remember(selectedTable, profile.coins) {
        mutableStateOf(minBuyInAllowed.toFloat())
    }
    val chosenBuyIn = buyInSlider.toLong().coerceIn(minBuyInAllowed, maxBuyInAllowed)

    BeachFeltBackground(picnicAlpha = 0.22f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top player bar
            Surface(
                color = FeltDeep.copy(alpha = 0.85f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, ActionGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarBadge(
                        avatarKey = profile.avatarKey,
                        avatarUri = profile.avatarUri,
                        size = 46.dp,
                        contentDescription = profile.displayName,
                        modifier = Modifier.clickable(onClick = onOpenProfile),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName.ifBlank { "Player" },
                            style = MaterialTheme.typography.titleMedium,
                            color = CardIvory,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        CoinPill(coins = profile.coins)
                    }
                    IconButton(
                        onClick = onOpenReferrals,
                        modifier = Modifier.testTag("open_referrals_button"),
                    ) {
                        Icon(Icons.Filled.CardGiftcard, contentDescription = "Invite and Earn", tint = ActionGold)
                    }
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("open_profile_button"),
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = "Profile and settings", tint = CardIvory)
                    }
                }
            }

            // Center custom TONGITS TA emblem with shine + fire halo
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
                TongitsTaEmblem(
                    size = 112.dp,
                    showShine = true,
                    showFireHalo = true,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Virtual coins only • Pick a table stake & buy-in to play",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CardIvory.copy(alpha = 0.82f),
                )
            }

            // Featured Practice vs AI Card
            Surface(
                color = FeltDeep.copy(alpha = 0.88f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.5.dp, ActionGold.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.SmartToy, contentDescription = null, tint = ActionGold, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Practice vs AI",
                            style = MaterialTheme.typography.titleLarge,
                            color = CardIvory,
                        )
                    }

                    // Table stake picker
                    Text("Table Stake", style = MaterialTheme.typography.labelLarge, color = ActionGold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rules.tableStakes.forEach { table ->
                            val selected = selectedTable.tableId == table.tableId
                            FilterChip(
                                selected = selected,
                                onClick = { selectedTable = table },
                                label = { Text(table.tableName, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ActionGold,
                                    selectedLabelColor = FeltDeep,
                                    labelColor = CardIvory,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Difficulty picker
                    Text("AI Difficulty", style = MaterialTheme.typography.labelLarge, color = ActionGold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AiDifficulty.entries.forEach { diff ->
                            FilterChip(
                                selected = selectedDiff == diff,
                                onClick = { selectedDiff = diff },
                                label = { Text(diff.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StatusOnline,
                                    selectedLabelColor = FeltDeep,
                                    labelColor = CardIvory,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Bot count
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Opponents (${botCount + 1} players)", style = MaterialTheme.typography.labelLarge, color = CardIvory)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 2, 3).forEach { count ->
                                FilterChip(
                                    selected = botCount == count,
                                    onClick = { botCount = count },
                                    label = { Text("$count Bot${if (count > 1) "s" else ""}") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ActionGold,
                                        selectedLabelColor = FeltDeep,
                                        labelColor = CardIvory,
                                    ),
                                )
                            }
                        }
                    }

                    // Buy-in slider (1M–10M capped to player balance)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Your Buy-In", style = MaterialTheme.typography.labelLarge, color = CardIvory)
                            Text(
                                text = "${formatCoinsShort(chosenBuyIn)} coins (Pot: ${formatCoinsShort(chosenBuyIn * (botCount + 1))})",
                                style = MaterialTheme.typography.labelMedium,
                                color = ActionGold,
                            )
                        }
                        Slider(
                            value = buyInSlider,
                            onValueChange = { buyInSlider = it },
                            valueRange = minBuyInAllowed.toFloat()..maxBuyInAllowed.coerceAtLeast(minBuyInAllowed + 1L).toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = ActionGold,
                                activeTrackColor = ActionGold,
                                inactiveTrackColor = CardIvory.copy(alpha = 0.25f),
                            ),
                        )
                    }

                    Button(
                        onClick = { onStartPractice(selectedTable, chosenBuyIn, botCount, selectedDiff) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ActionGold,
                            contentColor = FeltDeep,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("play_practice_button"),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Play Now — ${selectedTable.tableName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Multiplayer Mode Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    onClick = onOpenOnlineLobby,
                    color = FeltDeep.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CardIvory.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_online_lobby_button"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.Groups, contentDescription = null, tint = StatusOnline, modifier = Modifier.size(28.dp))
                        Text("Online Room", style = MaterialTheme.typography.titleMedium, color = CardIvory)
                        Text(
                            "6-char code & QR lobby synced via Firestore",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CardIvory.copy(alpha = 0.72f),
                        )
                    }
                }

                Surface(
                    onClick = onOpenLanLobby,
                    color = FeltDeep.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CardIvory.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_lan_lobby_button"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.WifiTethering, contentDescription = null, tint = ActionGold, modifier = Modifier.size(28.dp))
                        Text("LAN Hotspot", style = MaterialTheme.typography.titleMedium, color = CardIvory)
                        Text(
                            "Play offline on the same Wi-Fi hotspot",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CardIvory.copy(alpha = 0.72f),
                        )
                    }
                }
            }

            // Recent online rooms
            if (rooms.isNotEmpty()) {
                Surface(
                    color = FeltDeep.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ActionGold.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Your Online Rooms", style = MaterialTheme.typography.titleMedium, color = ActionGold)
                        rooms.take(4).forEach { room ->
                            Surface(
                                onClick = onOpenOnlineLobby,
                                color = FeltEmerald.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text("${room.tableName} • ${room.roomCode}", color = CardIvory, style = MaterialTheme.typography.labelLarge)
                                        Text("${room.memberUids.size}/${room.maxPlayers} players • ${room.status}", color = CardIvory.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium)
                                    }
                                    CoinPill(coins = room.potCoins, compact = true)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
