package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.rules.RulesConfig
import com.example.ui.components.AvatarBadge
import com.example.ui.components.BeachFeltBackground
import com.example.ui.theme.ActionGold
import com.example.ui.theme.CardIvory
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.StatusOffline

@Composable
fun ProfileSetupScreen(
    initialName: String,
    initialAvatarKey: String,
    rules: RulesConfig,
    isBusy: Boolean,
    onSave: (displayName: String, avatarKey: String, avatarUri: String?, referredBy: String?) -> Unit,
) {
    var displayName by remember { mutableStateOf(initialName.take(16)) }
    var selectedAvatar by remember { mutableStateOf(initialAvatarKey.ifBlank { "kuya" }) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var referralInput by remember { mutableStateOf("") }
    val validationError = remember(displayName) { rules.validateDisplayName(displayName) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
            selectedAvatar = "custom"
        }
    }

    BeachFeltBackground(picnicAlpha = 0.20f) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter),
        ) {
            Text(
                text = "Set Up Your Seat",
                style = MaterialTheme.typography.displaySmall,
                color = CardIvory,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pick your table name (2–16 chars) and avatar before joining the felt.",
                style = MaterialTheme.typography.bodyMedium,
                color = CardIvory.copy(alpha = 0.8f),
            )
            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                color = FeltDeep.copy(alpha = 0.86f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, ActionGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = "Choose Avatar",
                        style = MaterialTheme.typography.titleMedium,
                        color = ActionGold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        listOf("lola" to "Lola", "kuya" to "Kuya", "ate" to "Ate").forEach { (key, label) ->
                            val isSelected = selectedAvatar == key
                            Surface(
                                color = if (isSelected) ActionGold.copy(alpha = 0.22f) else FeltDeep,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) ActionGold else CardIvory.copy(alpha = 0.2f)),
                                modifier = Modifier
                                    .clickable { selectedAvatar = key; pickedPhotoUri = null }
                                    .padding(2.dp)
                                    .testTag("avatar_option_$key"),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    AvatarBadge(avatarKey = key, size = 56.dp, contentDescription = label)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(label, color = CardIvory, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("upload_avatar_button"),
                        border = BorderStroke(1.dp, ActionGold.copy(alpha = 0.6f)),
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = ActionGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (pickedPhotoUri != null) "Photo selected (512×512 crop target)" else "Upload Photo (Photo Picker)",
                            color = CardIvory,
                        )
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 16) displayName = it },
                        label = { Text("Display Name (2–16 chars)") },
                        singleLine = true,
                        isError = validationError != null && displayName.isNotEmpty(),
                        supportingText = {
                            if (validationError != null && displayName.isNotEmpty()) {
                                Text(validationError, color = StatusOffline)
                            } else {
                                Text("${displayName.trim().length}/16 characters", color = CardIvory.copy(alpha = 0.6f))
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ActionGold,
                            unfocusedBorderColor = CardIvory.copy(alpha = 0.3f),
                            focusedTextColor = CardIvory,
                            unfocusedTextColor = CardIvory,
                            focusedLabelColor = ActionGold,
                            unfocusedLabelColor = CardIvory.copy(alpha = 0.7f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("display_name_input"),
                    )

                    OutlinedTextField(
                        value = referralInput,
                        onValueChange = { if (it.length <= 12) referralInput = it.uppercase() },
                        label = { Text("Friend's Referral Code (optional)") },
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
                        onClick = {
                            onSave(
                                displayName.trim(),
                                selectedAvatar,
                                pickedPhotoUri?.toString(),
                                referralInput.trim().ifBlank { null },
                            )
                        },
                        enabled = !isBusy && validationError == null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ActionGold,
                            contentColor = FeltDeep,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_profile_button"),
                    ) {
                        Text(
                            text = if (isBusy) "Saving..." else "Enter the Table",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
