package com.example.game.model

import java.util.UUID

enum class Suit(val symbol: String, val displayName: String, val isRed: Boolean) {
    CLUBS("♣", "Clubs", false),
    DIAMONDS("♦", "Diamonds", true),
    HEARTS("♥", "Hearts", true),
    SPADES("♠", "Spades", false),
}

enum class Rank(val label: String, val sortOrder: Int, val firstThreeValue: Int, val defaultPoints: Int) {
    ACE("A", 1, 14, 1),
    TWO("2", 2, 2, 2),
    THREE("3", 3, 3, 3),
    FOUR("4", 4, 4, 4),
    FIVE("5", 5, 5, 5),
    SIX("6", 6, 6, 6),
    SEVEN("7", 7, 7, 7),
    EIGHT("8", 8, 8, 8),
    NINE("9", 9, 9, 9),
    TEN("10", 10, 10, 10),
    JACK("J", 11, 11, 10),
    QUEEN("Q", 12, 12, 10),
    KING("K", 13, 13, 10),
}

data class Card(
    val suit: Suit,
    val rank: Rank,
    val id: String = "${rank.label}_${suit.name}",
) {
    fun shortLabel(): String = "${rank.label}${suit.symbol}"
    fun accessibilityLabel(): String = "${rank.label} of ${suit.displayName}"
}

enum class MeldType { SET, RUN }

data class Meld(
    val id: String = UUID.randomUUID().toString(),
    val ownerSeatIndex: Int,
    val type: MeldType,
    val cards: List<Card>,
) {
    fun sortedCards(): List<Card> = when (type) {
        MeldType.SET -> cards.sortedBy { it.suit.ordinal }
        MeldType.RUN -> cards.sortedBy { it.rank.sortOrder }
    }
}

enum class AiDifficulty(val label: String, val description: String) {
    EASY("Easy", "Relaxed pace, basic meld-making"),
    MEDIUM("Medium", "Prioritizes melds & safe discards"),
    HARD("Hard", "Tracks discards, weighs EV & Taya"),
}

enum class GameMode(val label: String) {
    PRACTICE_AI("Practice vs AI"),
    ONLINE_ROOM("Online Room"),
    LAN_HOTSPOT("LAN Hotspot"),
}

enum class ConnectionStatus(val label: String) {
    LOCAL("Offline / Local"),
    CONNECTED("Connected"),
    HOST_LAN("LAN Host"),
    RECONNECTING("Reconnecting"),
    DISCONNECTED("Disconnected"),
}

enum class TurnSubPhase {
    MUST_DRAW,
    MUST_ACT_OR_DISCARD,
}

enum class GamePhase {
    PRE_ROUND_BUY_IN,
    FIRST_THREE,
    PLAYING,
    ROUND_OVER,
}

data class FirstThreeDraw(
    val seatIndex: Int,
    val cards: List<Card>,
    val highestCard: Card,
    val wasTieBrokenBySuit: Boolean = false,
)

data class FirstThreeResult(
    val draws: List<FirstThreeDraw>,
    val winningSeatIndex: Int,
    val turnOrder: List<Int>,
    val tieBreakSummary: String? = null,
)

data class PlayerSeat(
    val seatIndex: Int,
    val playerId: String,
    val displayName: String,
    val avatarKey: String,
    val avatarUrl: String? = null,
    val isHuman: Boolean,
    val difficulty: AiDifficulty? = null,
    val coins: Long,
    val buyIn: Long,
    val tayaStake: Long = 0L,
    val hand: List<Card> = emptyList(),
    val melds: List<Meld> = emptyList(),
    val sapawLockTurns: Int = 0,
    val isConnected: Boolean = true,
    val disconnectedSecondsLeft: Int = 0,
    val lastStatusBadge: String = "Ready",
    val isAutoPlaying: Boolean = false,
)

enum class WinReason(val label: String) {
    TONGITS("TONG-ITS!"),
    FIGHT("FIGHT WIN"),
    DECK_OUT("DECK OUT"),
    FORFEIT("FORFEIT"),
}

data class RoundSettlement(
    val winnerSeatIndex: Int,
    val winReason: WinReason,
    val coinDeltas: Map<Int, Long>,
    val remainingPointsBySeat: Map<Int, Int>,
    val potDistributed: Long,
    val summary: String,
)

data class TableConfig(
    val tableId: String,
    val tableName: String,
    val stakePerPoint: Long,
    val tayaBySeat: List<Long>,
    val minBuyIn: Long,
    val maxBuyIn: Long,
)

data class GameState(
    val gameId: String = UUID.randomUUID().toString(),
    val mode: GameMode,
    val tableConfig: TableConfig,
    val roomCode: String? = null,
    val connectionStatus: ConnectionStatus = ConnectionStatus.LOCAL,
    val phase: GamePhase = GamePhase.PRE_ROUND_BUY_IN,
    val turnSubPhase: TurnSubPhase = TurnSubPhase.MUST_DRAW,
    val seats: List<PlayerSeat>,
    val stockPile: List<Card> = emptyList(),
    val discardPile: List<Card> = emptyList(),
    val firstThreeResult: FirstThreeResult? = null,
    val turnOrder: List<Int> = emptyList(),
    val activeTurnIndex: Int = 0,
    val turnNumber: Int = 1,
    val turnSecondsRemaining: Int = 25,
    val potCoins: Long = 0L,
    val settlement: RoundSettlement? = null,
    val lastEventMessage: String = "Ready to deal!",
    val discardedHistory: List<Card> = emptyList(),
    val roundNumber: Int = 1,
) {
    val activeSeatIndex: Int
        get() = turnOrder.getOrNull(activeTurnIndex) ?: seats.firstOrNull()?.seatIndex ?: 0

    val activeSeat: PlayerSeat?
        get() = seats.firstOrNull { it.seatIndex == activeSeatIndex }

    val topDiscard: Card?
        get() = discardPile.lastOrNull()
}

sealed interface GameIntent {
    data class DrawFromStock(val seatIndex: Int) : GameIntent
    data class DrawFromDiscard(val seatIndex: Int) : GameIntent
    data class DropMeld(val seatIndex: Int, val cardIds: List<String>) : GameIntent
    data class SapawCard(val seatIndex: Int, val cardId: String, val targetMeldId: String) : GameIntent
    data class DiscardCard(val seatIndex: Int, val cardId: String) : GameIntent
    data class DeclareFight(val seatIndex: Int) : GameIntent
    data class DeclareTongits(val seatIndex: Int) : GameIntent
    data class ForfeitSeat(val seatIndex: Int) : GameIntent
}

sealed interface ActionResult {
    data class Valid(val newState: GameState, val message: String) : ActionResult
    data class Rejected(val reason: String) : ActionResult
}
