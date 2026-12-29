package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarKey: String = "lola",
    val avatarUri: String? = null,
    val coins: Long = 5_000_000L,
    val referralCode: String = "",
    val referredBy: String? = null,
    val profileCompleted: Boolean = false,
    val gamesPlayed: Long = 0L,
    val gamesWon: Long = 0L,
    val tongitsWins: Long = 0L,
    val invitesCompleted: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val id: String = "",
    val inviteeLabel: String = "",
    val referralCode: String = "",
    val status: String = "PENDING",
    val rewardCoins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val tableId: String = "barkada",
    val tableName: String = "Barkada Table",
    val status: String = "WAITING",
    val maxPlayers: Long = 4L,
    val memberUids: List<String> = emptyList(),
    val potCoins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
