package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auth.GoogleSignInButton
import com.example.game.model.Card
import com.example.game.model.Rank
import com.example.game.model.Suit
import com.example.ui.components.BeachFeltBackground
import com.example.ui.components.PlayingCardView
import com.example.ui.theme.ActionGold
import com.example.ui.theme.CardIvory
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.StatusOffline

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }

    BeachFeltBackground(picnicAlpha = 0.24f) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
        ) {
            // Hero pill badge
            Surface(
                color = FeltDeep.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ActionGold.copy(alpha = 0.6f)),
            ) {
                Text(
                    text = "VIRTUAL COINS ONLY • NO REAL MONEY",
                    color = ActionGold,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }

            // Center hero custom emblem with live shining sheen & warm fire glow
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                com.example.ui.components.TongitsTaEmblem(
                    size = 196.dp,
                    showShine = true,
                    showFireHalo = true,
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "TONG-ITS TA",
                    style = MaterialTheme.typography.displayLarge,
                    color = CardIvory,
                    fontSize = 38.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Classic beachside Tong-its with AI practice, online barkada rooms, and offline Wi-Fi hotspot play.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = CardIvory.copy(alpha = 0.86f),
                    textAlign = TextAlign.Center,
                )
            }

            // Bottom sign-in action card
            Surface(
                color = FeltDeep.copy(alpha = 0.86f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, ActionGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp),
                ) {
                    Text(
                        text = "Sign in to sync your virtual coins, referral rewards, and online rooms.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CardIvory.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    GoogleSignInButton(
                        onAuthSuccess = onAuthSuccess,
                        onAuthError = { errorMessage = it },
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = errorMessage!!,
                            color = StatusOffline,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = ActionGold.copy(alpha = 0.8f),
                            modifier = Modifier.height(14.dp),
                        )
                        Text(
                            text = "Email & Facebook login require Firebase Console setup.",
                            color = CardIvory.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
