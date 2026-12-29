package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.sp
import com.example.data.ReferralRecord
import com.example.data.UserProfile
import com.example.game.rules.RulesConfig
import com.example.ui.components.AvatarBadge
import com.example.ui.components.BeachFeltBackground
import com.example.ui.components.CoinPill
import com.example.ui.components.formatCoinsFull
import com.example.ui.components.formatCoinsShort
import com.example.ui.theme.ActionGold
import com.example.ui.theme.CardIvory
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline

@Composable
fun ReferralsScreen(
    profile: UserProfile,
    referrals: List<ReferralRecord>,
    rules: RulesConfig,
    onLogInvite: (String) -> Unit,
    onCopied: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val shareLink = "https://tongitsta.app/invite?code=${profile.referralCode}"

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
                Text("Invite & Earn", style = MaterialTheme.typography.headlineMedium, color = CardIvory)
            }

            Surface(
                color = FeltDeep.copy(alpha = 0.88f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.5.dp, ActionGold),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = ActionGold, modifier = Modifier.height(40.dp))
                    Text(
                        text = "Earn ${formatCoinsShort(rules.economy.referralRewardCoins)} Virtual Coins",
                        style = MaterialTheme.typography.titleLarge,
                        color = ActionGold,
                    )
                    Text(
                        text = "Your friend gets ${formatCoinsShort(rules.economy.inviteeBonusCoins)} welcome coins once they complete their profile. One reward per invitee, validated server-side.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CardIvory.copy(alpha = 0.82f),
                    )
                    Surface(
                        color = CardIvory,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            text = profile.referralCode.ifBlank { "TONGITSTA" },
                            color = FeltDeep,
                            style = MaterialTheme.typography.headlineMedium,
                            letterSpacing = 3.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Referral Code", shareLink))
                                onCopied("Referral link copied!")
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            border = BorderStroke(1.dp, ActionGold),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = ActionGold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy", color = CardIvory)
                        }
                        Button(
                            onClick = {
                                onLogInvite("Shared invite")
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Tara, Tong-its ta! Use my code ${profile.referralCode} for ${formatCoinsShort(rules.economy.inviteeBonusCoins)} virtual coins: $shareLink",
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share via"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ActionGold, contentColor = FeltDeep),
                            modifier = Modifier.weight(1.2f).height(48.dp).testTag("share_referral_button"),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Surface(
                color = FeltDeep.copy(alpha = 0.84f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, CardIvory.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Invite Progress (${profile.invitesCompleted} rewarded)",
                        style = MaterialTheme.typography.titleMedium,
                        color = CardIvory,
                    )
                    if (referrals.isEmpty()) {
                        Text(
                            text = "No invites shared yet. Tap Share to invite your barkada!",
                            color = CardIvory.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        referrals.forEach { rec ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(rec.inviteeLabel, color = CardIvory, style = MaterialTheme.typography.labelLarge)
                                    Text(rec.status, color = if (rec.status == "REWARDED") StatusOnline else ActionGold, style = MaterialTheme.typography.labelSmall)
                                }
                                CoinPill(coins = rec.rewardCoins, compact = true, prefix = "+")
                            }
                            HorizontalDivider(color = CardIvory.copy(alpha = 0.1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileSettingsScreen(
    profile: UserProfile,
    reducedMotion: Boolean,
    onToggleReducedMotion: (Boolean) -> Unit,
    onEditProfile: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var showDeleteConfirm by remember { mutableStateOf(false) }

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
                Text("Profile & Privacy", style = MaterialTheme.typography.headlineMedium, color = CardIvory)
            }

            Surface(
                color = FeltDeep.copy(alpha = 0.88f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, ActionGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AvatarBadge(avatarKey = profile.avatarKey, avatarUri = profile.avatarUri, size = 76.dp)
                    Text(profile.displayName.ifBlank { "Player" }, style = MaterialTheme.typography.headlineMedium, color = CardIvory)
                    CoinPill(coins = profile.coins)
                    Text(
                        text = "${formatCoinsFull(profile.coins)} virtual coins • No cash value",
                        color = CardIvory.copy(alpha = 0.65f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        StatBlock("Played", "${profile.gamesPlayed}")
                        StatBlock("Won", "${profile.gamesWon}")
                        StatBlock("Tong-its", "${profile.tongitsWins}")
                    }
                    OutlinedButton(
                        onClick = onEditProfile,
                        border = BorderStroke(1.dp, ActionGold),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Edit Name & Avatar", color = ActionGold)
                    }
                }
            }

            Surface(
                color = FeltDeep.copy(alpha = 0.86f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, CardIvory.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reduced Motion", color = CardIvory, style = MaterialTheme.typography.titleMedium)
                            Text("Tone down card fan & lift animations", color = CardIvory.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(checked = reducedMotion, onCheckedChange = onToggleReducedMotion)
                    }

                    HorizontalDivider(color = CardIvory.copy(alpha = 0.14f))

                    Text("Privacy & Play Store Compliance", color = ActionGold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "• Virtual coins only — zero real-money wagering, deposits, or cash-outs.\n• Profile photos use Android Photo Picker (no storage permissions).\n• Camera permission is optional and requested only for QR room scanning.\n• Local network multicast is used solely for offline Wi-Fi hotspot tables.\n• Your profile data is stored privately under your authenticated UID in Cloud Firestore.",
                        color = CardIvory.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.weight(1f).height(48.dp),
                            border = BorderStroke(1.dp, CardIvory.copy(alpha = 0.4f)),
                        ) {
                            Icon(Icons.Filled.Logout, contentDescription = null, tint = CardIvory)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign Out", color = CardIvory)
                        }
                        Button(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusOffline, contentColor = CardIvory),
                            modifier = Modifier.weight(1.1f).height(48.dp).testTag("delete_account_button"),
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete Data")
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = FeltDeep,
            titleContentColor = StatusOffline,
            textContentColor = CardIvory,
            title = { Text("Delete Account & Data?") },
            text = {
                Text("This permanently removes your profile, virtual coin balance, referral history, and Firebase login.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusOffline, contentColor = CardIvory),
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = CardIvory)
                }
            },
        )
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = ActionGold, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, color = CardIvory.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
    }
}
