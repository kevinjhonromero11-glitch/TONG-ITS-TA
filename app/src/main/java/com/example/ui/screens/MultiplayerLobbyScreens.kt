package com.example.ui.screens

import android.Manifest
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GameRoom
import com.example.game.model.AiDifficulty
import com.example.game.model.ConnectionStatus
import com.example.game.model.GameMode
import com.example.game.model.TableConfig
import com.example.game.rules.RulesConfig
import com.example.network.LanHostStatus
import com.example.ui.components.BeachFeltBackground
import com.example.ui.components.QrInviteCard
import com.example.ui.components.formatCoinsShort
import com.example.ui.theme.ActionGold
import com.example.ui.theme.CardIvory
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.StatusOnline

@Composable
fun OnlineRoomLobbyScreen(
    rules: RulesConfig,
    activeRoom: GameRoom?,
    userCoins: Long,
    isBusy: Boolean,
    onCreateRoom: (TableConfig, Long, Int) -> Unit,
    onJoinRoom: (String, Long) -> Unit,
    onStartMatchFromRoom: (TableConfig, Long, String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var selectedTable by remember { mutableStateOf(rules.tableStakes.first()) }
    var joinCode by remember { mutableStateOf("") }
    var cameraNotice by remember { mutableStateOf<String?>(null) }

    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraNotice = if (granted) {
            "Camera ready for QR room code scanning."
        } else {
            "Camera permission denied. Enter the 6-character code manually."
        }
    }

    BeachFeltBackground(picnicAlpha = 0.20f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CardIvory)
                }
                Text("Online Room", style = MaterialTheme.typography.headlineMedium, color = CardIvory)
            }

            if (activeRoom != null) {
                Surface(
                    color = FeltDeep.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.5.dp, ActionGold),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("${activeRoom.tableName} Lobby", style = MaterialTheme.typography.titleLarge, color = ActionGold)
                        QrInviteCard(
                            payload = "tongitsta://room/${activeRoom.roomCode}",
                            roomCode = activeRoom.roomCode,
                        )
                        Text(
                            text = "${activeRoom.memberUids.size}/${activeRoom.maxPlayers} players joined • Pot ${formatCoinsShort(activeRoom.potCoins)}",
                            color = CardIvory,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Join my TONG-ITS TA room! Code: ${activeRoom.roomCode}")
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share room code"))
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.dp, ActionGold),
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, tint = ActionGold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share", color = CardIvory)
                            }
                            Button(
                                onClick = {
                                    val table = rules.tableStakes.firstOrNull { it.tableId == activeRoom.tableId } ?: rules.tableStakes.first()
                                    onStartMatchFromRoom(table, table.minBuyIn.coerceAtMost(userCoins), activeRoom.roomCode)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ActionGold, contentColor = FeltDeep),
                                modifier = Modifier.weight(1.2f).height(48.dp),
                            ) {
                                Text("Start Round", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Create Room Card
            Surface(
                color = FeltDeep.copy(alpha = 0.86f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, ActionGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Create Room", style = MaterialTheme.typography.titleMedium, color = ActionGold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rules.tableStakes.forEach { table ->
                            FilterChip(
                                selected = selectedTable.tableId == table.tableId,
                                onClick = { selectedTable = table },
                                label = { Text(table.tableName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ActionGold,
                                    selectedLabelColor = FeltDeep,
                                    labelColor = CardIvory,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Button(
                        onClick = { onCreateRoom(selectedTable, selectedTable.minBuyIn.coerceAtMost(userCoins), 4) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ActionGold, contentColor = FeltDeep),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_online_room_button"),
                    ) {
                        Text(if (isBusy) "Creating..." else "Create 6-Char Room", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Join Room Card
            Surface(
                color = FeltDeep.copy(alpha = 0.86f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, CardIvory.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Join Room", style = MaterialTheme.typography.titleMedium, color = CardIvory)
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { if (it.length <= 6) joinCode = it.uppercase() },
                        label = { Text("6-Character Room Code") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ActionGold,
                            unfocusedBorderColor = CardIvory.copy(alpha = 0.3f),
                            focusedTextColor = CardIvory,
                            unfocusedTextColor = CardIvory,
                            focusedLabelColor = ActionGold,
                            unfocusedLabelColor = CardIvory.copy(alpha = 0.7f),
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("join_room_code_input"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { cameraPermission.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.weight(1f).height(48.dp),
                            border = BorderStroke(1.dp, ActionGold.copy(alpha = 0.6f)),
                        ) {
                            Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan QR", tint = ActionGold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan QR", color = CardIvory)
                        }
                        Button(
                            onClick = { onJoinRoom(joinCode, selectedTable.minBuyIn.coerceAtMost(userCoins)) },
                            enabled = !isBusy && joinCode.length == 6,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusOnline, contentColor = FeltDeep),
                            modifier = Modifier.weight(1.2f).height(48.dp),
                        ) {
                            Text("Join Room", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (cameraNotice != null) {
                        Text(cameraNotice!!, color = ActionGold, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun LanHotspotLobbyScreen(
    lanStatus: LanHostStatus,
    rules: RulesConfig,
    userCoins: Long,
    onHostLan: () -> Unit,
    onJoinLan: (ip: String, code: String) -> Unit,
    onStartLocalMatch: (TableConfig, Long, String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var hostIpInput by remember { mutableStateOf(lanStatus.hostIp) }
    var roomCodeInput by remember { mutableStateOf("") }

    BeachFeltBackground(picnicAlpha = 0.20f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CardIvory)
                }
                Text("LAN Hotspot", style = MaterialTheme.typography.headlineMedium, color = CardIvory)
            }

            Surface(
                color = FeltDeep.copy(alpha = 0.88f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.5.dp, ActionGold.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Filled.WifiTethering, contentDescription = null, tint = ActionGold, modifier = Modifier.height(36.dp))
                    Text(
                        text = lanStatus.statusMessage,
                        color = if (lanStatus.isHosting || lanStatus.isConnectedClient) StatusOnline else CardIvory,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (lanStatus.isHosting && lanStatus.roomCode.isNotEmpty()) {
                        QrInviteCard(
                            payload = lanStatus.invitePayload(),
                            roomCode = lanStatus.roomCode,
                        )
                        Text(
                            text = "Host IP: ${lanStatus.hostIp}:${lanStatus.port} • Peers: ${lanStatus.connectedPeers}",
                            color = CardIvory,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Button(
                            onClick = {
                                val table = rules.tableStakes.first()
                                onStartLocalMatch(table, table.minBuyIn.coerceAtMost(userCoins), lanStatus.roomCode)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ActionGold, contentColor = FeltDeep),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Start LAN Table", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onHostLan,
                            colors = ButtonDefaults.buttonColors(containerColor = ActionGold, contentColor = FeltDeep),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("host_lan_button"),
                        ) {
                            Text("Host LAN Hotspot Server", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Surface(
                color = FeltDeep.copy(alpha = 0.86f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, CardIvory.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Join Friend's Hotspot", style = MaterialTheme.typography.titleMedium, color = CardIvory)
                    OutlinedTextField(
                        value = hostIpInput,
                        onValueChange = { hostIpInput = it },
                        label = { Text("Host IP Address (e.g. 192.168.43.1)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ActionGold,
                            unfocusedBorderColor = CardIvory.copy(alpha = 0.3f),
                            focusedTextColor = CardIvory,
                            unfocusedTextColor = CardIvory,
                            focusedLabelColor = ActionGold,
                            unfocusedLabelColor = CardIvory.copy(alpha = 0.7f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = roomCodeInput,
                        onValueChange = { if (it.length <= 6) roomCodeInput = it.uppercase() },
                        label = { Text("6-Character Room Code") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ActionGold,
                            unfocusedBorderColor = CardIvory.copy(alpha = 0.3f),
                            focusedTextColor = CardIvory,
                            unfocusedTextColor = CardIvory,
                            focusedLabelColor = ActionGold,
                            unfocusedLabelColor = CardIvory.copy(alpha = 0.7f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onJoinLan(hostIpInput, roomCodeInput) },
                        enabled = hostIpInput.isNotBlank() && roomCodeInput.length == 6,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusOnline, contentColor = FeltDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Connect on Local Network", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
