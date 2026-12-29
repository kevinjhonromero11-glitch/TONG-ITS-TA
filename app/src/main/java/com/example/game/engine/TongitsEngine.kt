package com.example.game.engine

import com.example.game.model.ActionResult
import com.example.game.model.Card
import com.example.game.model.ConnectionStatus
import com.example.game.model.FirstThreeDraw
import com.example.game.model.FirstThreeResult
import com.example.game.model.GameIntent
import com.example.game.model.GameMode
import com.example.game.model.GamePhase
import com.example.game.model.GameState
import com.example.game.model.Meld
import com.example.game.model.PlayerSeat
import com.example.game.model.Rank
import com.example.game.model.RoundSettlement
import com.example.game.model.Suit
import com.example.game.model.TableConfig
import com.example.game.model.TurnSubPhase
import com.example.game.model.WinReason
import com.example.game.rules.RulesConfig
import kotlin.random.Random

class TongitsEngine(
    val rules: RulesConfig = RulesConfig.default(),
) {

    fun createStandardDeck(): List<Card> =
        Suit.entries.flatMap { suit ->
            Rank.entries.map { rank -> Card(suit = suit, rank = rank) }
        }

    fun shuffleDeck(random: Random = Random.Default): List<Card> =
        createStandardDeck().shuffled(random)

    fun createInitialGame(
        mode: GameMode,
        tableConfig: TableConfig,
        seats: List<PlayerSeat>,
        roomCode: String? = null,
        connectionStatus: ConnectionStatus = ConnectionStatus.LOCAL,
        roundNumber: Int = 1,
    ): GameState {
        require(seats.size in rules.gameplay.minPlayers..rules.gameplay.maxPlayers) {
            "Tong-its supports ${rules.gameplay.minPlayers}-${rules.gameplay.maxPlayers} players."
        }
        val pot = seats.sumOf { it.buyIn }
        val normalizedSeats = seats.mapIndexed { idx, seat ->
            seat.copy(
                seatIndex = idx,
                hand = emptyList(),
                melds = emptyList(),
                sapawLockTurns = 0,
                tayaStake = tableConfig.tayaBySeat.getOrElse(idx) { tableConfig.tayaBySeat.last() },
                lastStatusBadge = "Ready",
            )
        }
        return GameState(
            mode = mode,
            tableConfig = tableConfig,
            roomCode = roomCode,
            connectionStatus = connectionStatus,
            phase = GamePhase.FIRST_THREE,
            seats = normalizedSeats,
            potCoins = pot,
            turnSecondsRemaining = rules.gameplay.turnTimerSeconds,
            roundNumber = roundNumber,
            lastEventMessage = "Drawing First Three for turn order...",
        )
    }

    fun runFirstThree(state: GameState, random: Random = Random.Default): GameState {
        val deck = shuffleDeck(random).toMutableList()
        val draws = state.seats.map { seat ->
            val drawn = List(3) { deck.removeAt(0) }
            val highest = drawn.maxWith(cardComparatorForFirstThree())
            FirstThreeDraw(
                seatIndex = seat.seatIndex,
                cards = drawn,
                highestCard = highest,
            )
        }

        // Rank draws by highest card value, then suit order, then remaining sorted cards
        val ranked = draws.sortedWith { a, b ->
            val cmp = cardComparatorForFirstThree().compare(b.highestCard, a.highestCard)
            if (cmp != 0) cmp
            else {
                val aSorted = a.cards.sortedWith(cardComparatorForFirstThree().reversed())
                val bSorted = b.cards.sortedWith(cardComparatorForFirstThree().reversed())
                aSorted.zip(bSorted).firstNotNullOfOrNull { (ac, bc) ->
                    val c = cardComparatorForFirstThree().compare(bc, ac)
                    if (c != 0) c else null
                } ?: 0
            }
        }

        val topValue = firstThreeRankValue(ranked.first().highestCard.rank)
        val tiedByRank = draws.filter { firstThreeRankValue(it.highestCard.rank) == topValue }
        val tieBrokenBySuit = tiedByRank.size > 1

        val finalDraws = draws.map { draw ->
            draw.copy(wasTieBrokenBySuit = tieBrokenBySuit && tiedByRank.any { it.seatIndex == draw.seatIndex })
        }

        val winnerSeatIndex = ranked.first().seatIndex
        val seatCount = state.seats.size
        val turnOrder = (0 until seatCount).map { offset -> (winnerSeatIndex + offset) % seatCount }

        // Assign distinct Taya stakes from table config ordered by seat turn order
        val updatedSeats = state.seats.map { seat ->
            val orderPos = turnOrder.indexOf(seat.seatIndex).coerceAtLeast(0)
            val stake = state.tableConfig.tayaBySeat.getOrElse(orderPos) {
                state.tableConfig.tayaBySeat.lastOrNull() ?: 100_000L
            }
            seat.copy(
                tayaStake = stake,
                lastStatusBadge = if (seat.seatIndex == winnerSeatIndex) "1st Turn" else "#${orderPos + 1}",
            )
        }

        val winnerName = updatedSeats.first { it.seatIndex == winnerSeatIndex }.displayName
        val winnerCard = ranked.first().highestCard.shortLabel()
        val tieSummary = if (tieBrokenBySuit) {
            "Tie on ${ranked.first().highestCard.rank.label}! Broken by suit order (${rules.firstThreeSuitOrder.joinToString(" < ") { it.symbol }})."
        } else null

        val result = FirstThreeResult(
            draws = finalDraws,
            winningSeatIndex = winnerSeatIndex,
            turnOrder = turnOrder,
            tieBreakSummary = tieSummary,
        )

        return state.copy(
            phase = GamePhase.FIRST_THREE,
            seats = updatedSeats,
            firstThreeResult = result,
            turnOrder = turnOrder,
            activeTurnIndex = 0,
            lastEventMessage = "$winnerName wins First Three with $winnerCard!",
        )
    }

    fun dealRound(state: GameState, random: Random = Random.Default): GameState {
        val turnOrder = state.turnOrder.ifEmpty { state.seats.map { it.seatIndex } }
        val firstSeat = turnOrder.first()
        val deck = shuffleDeck(random).toMutableList()

        val updatedSeats = state.seats.map { seat ->
            val count = if (seat.seatIndex == firstSeat) {
                rules.gameplay.handSize + rules.gameplay.dealerExtraCards
            } else {
                rules.gameplay.handSize
            }
            val hand = List(count) { deck.removeAt(0) }
                .sortedWith(compareBy({ it.suit.ordinal }, { it.rank.sortOrder }))
            seat.copy(
                hand = hand,
                melds = emptyList(),
                sapawLockTurns = 0,
                lastStatusBadge = if (seat.seatIndex == firstSeat) "Dealer" else "Waiting",
            )
        }

        val firstName = updatedSeats.first { it.seatIndex == firstSeat }.displayName
        return state.copy(
            phase = GamePhase.PLAYING,
            turnSubPhase = TurnSubPhase.MUST_ACT_OR_DISCARD, // First player already holds 13 cards
            seats = updatedSeats,
            stockPile = deck,
            discardPile = emptyList(),
            turnOrder = turnOrder,
            activeTurnIndex = 0,
            turnNumber = 1,
            turnSecondsRemaining = rules.gameplay.turnTimerSeconds,
            discardedHistory = emptyList(),
            settlement = null,
            lastEventMessage = "$firstName starts with ${rules.gameplay.handSize + rules.gameplay.dealerExtraCards} cards.",
        )
    }

    fun applyIntent(state: GameState, intent: GameIntent): ActionResult {
        if (state.phase != GamePhase.PLAYING) {
            return ActionResult.Rejected("Round is not currently active.")
        }

        return when (intent) {
            is GameIntent.DrawFromStock -> handleDrawStock(state, intent.seatIndex)
            is GameIntent.DrawFromDiscard -> handleDrawDiscard(state, intent.seatIndex)
            is GameIntent.DropMeld -> handleDropMeld(state, intent.seatIndex, intent.cardIds)
            is GameIntent.SapawCard -> handleSapaw(state, intent.seatIndex, intent.cardId, intent.targetMeldId)
            is GameIntent.DiscardCard -> handleDiscard(state, intent.seatIndex, intent.cardId)
            is GameIntent.DeclareFight -> handleFight(state, intent.seatIndex)
            is GameIntent.DeclareTongits -> handleDeclareTongits(state, intent.seatIndex)
            is GameIntent.ForfeitSeat -> handleForfeit(state, intent.seatIndex)
        }
    }

    fun canDeclareFight(state: GameState, seatIndex: Int): Boolean {
        if (state.phase != GamePhase.PLAYING) return false
        if (state.activeSeatIndex != seatIndex) return false
        if (state.turnSubPhase != TurnSubPhase.MUST_DRAW) return false
        val seat = state.seats.firstOrNull { it.seatIndex == seatIndex } ?: return false
        if (seat.sapawLockTurns > 0) return false
        val pts = MeldValidator.calculatePoints(seat.hand, rules)
        return seat.melds.isNotEmpty() || pts <= rules.gameplay.maxFightPointsThreshold
    }

    fun canDrawDiscard(state: GameState, seatIndex: Int): Boolean {
        if (state.phase != GamePhase.PLAYING) return false
        if (state.activeSeatIndex != seatIndex) return false
        if (state.turnSubPhase != TurnSubPhase.MUST_DRAW) return false
        val top = state.topDiscard ?: return false
        val seat = state.seats.firstOrNull { it.seatIndex == seatIndex } ?: return false
        return MeldValidator.canFormMeldWithCard(seat.hand, top, rules)
    }

    private fun handleDrawStock(state: GameState, seatIndex: Int): ActionResult {
        if (state.activeSeatIndex != seatIndex) return ActionResult.Rejected("Not your turn.")
        if (state.turnSubPhase != TurnSubPhase.MUST_DRAW) return ActionResult.Rejected("You already drew this turn.")
        if (state.stockPile.isEmpty()) {
            return ActionResult.Valid(settleDeckOut(state), "Stock is empty — Deck Out!")
        }

        val drawn = state.stockPile.last()
        val remainingStock = state.stockPile.dropLast(1)
        val updatedSeats = state.seats.map { seat ->
            if (seat.seatIndex == seatIndex) {
                seat.copy(
                    hand = seat.hand + drawn,
                    lastStatusBadge = "Drew",
                )
            } else seat
        }
        val actor = updatedSeats.first { it.seatIndex == seatIndex }.displayName
        val newState = state.copy(
            seats = updatedSeats,
            stockPile = remainingStock,
            turnSubPhase = TurnSubPhase.MUST_ACT_OR_DISCARD,
            lastEventMessage = "$actor drew from stock.",
        )
        return ActionResult.Valid(newState, "$actor drew a card.")
    }

    private fun handleDrawDiscard(state: GameState, seatIndex: Int): ActionResult {
        if (state.activeSeatIndex != seatIndex) return ActionResult.Rejected("Not your turn.")
        if (state.turnSubPhase != TurnSubPhase.MUST_DRAW) return ActionResult.Rejected("You already drew this turn.")
        val top = state.topDiscard ?: return ActionResult.Rejected("Discard pile is empty.")
        val seat = state.seats.first { it.seatIndex == seatIndex }

        if (!MeldValidator.canFormMeldWithCard(seat.hand, top, rules)) {
            return ActionResult.Rejected("You can only pick up ${top.shortLabel()} to complete a meld.")
        }

        val newDiscard = state.discardPile.dropLast(1)
        val updatedSeats = state.seats.map { s ->
            if (s.seatIndex == seatIndex) {
                s.copy(hand = s.hand + top, lastStatusBadge = "Picked ${top.shortLabel()}")
            } else s
        }
        val actor = seat.displayName
        return ActionResult.Valid(
            state.copy(
                seats = updatedSeats,
                discardPile = newDiscard,
                turnSubPhase = TurnSubPhase.MUST_ACT_OR_DISCARD,
                lastEventMessage = "$actor picked ${top.shortLabel()} from discard!",
            ),
            "Picked ${top.shortLabel()} — drop your meld!",
        )
    }

    private fun handleDropMeld(state: GameState, seatIndex: Int, cardIds: List<String>): ActionResult {
        if (state.activeSeatIndex != seatIndex) return ActionResult.Rejected("Not your turn.")
        if (state.turnSubPhase != TurnSubPhase.MUST_ACT_OR_DISCARD) {
            return ActionResult.Rejected("Draw a card before dropping a meld.")
        }
        val seat = state.seats.first { it.seatIndex == seatIndex }
        val chosen = cardIds.mapNotNull { id -> seat.hand.firstOrNull { it.id == id } }
        if (chosen.size != cardIds.size) return ActionResult.Rejected("Selected cards are not in your hand.")

        val type = MeldValidator.classifyMeld(chosen, rules)
            ?: return ActionResult.Rejected("Select 3+ cards of the same rank or a consecutive suited run.")

        val newMeld = Meld(
            ownerSeatIndex = seatIndex,
            type = type,
            cards = chosen.sortedBy { it.rank.sortOrder },
        )
        val remainingHand = seat.hand.filterNot { it.id in cardIds }
        val updatedSeats = state.seats.map { s ->
            if (s.seatIndex == seatIndex) {
                s.copy(
                    hand = remainingHand,
                    melds = s.melds + newMeld,
                    lastStatusBadge = "Melded ${type.name}",
                )
            } else s
        }
        val nextState = state.copy(
            seats = updatedSeats,
            lastEventMessage = "${seat.displayName} dropped a ${type.name.lowercase()} (${newMeld.sortedCards().joinToString(" ") { it.shortLabel() }}).",
        )

        if (remainingHand.isEmpty()) {
            return ActionResult.Valid(settleWin(nextState, seatIndex, WinReason.TONGITS), "TONG-ITS!")
        }
        return ActionResult.Valid(nextState, "Meld dropped!")
    }

    private fun handleSapaw(
        state: GameState,
        seatIndex: Int,
        cardId: String,
        targetMeldId: String,
    ): ActionResult {
        if (state.activeSeatIndex != seatIndex) return ActionResult.Rejected("Not your turn.")
        if (state.turnSubPhase != TurnSubPhase.MUST_ACT_OR_DISCARD) {
            return ActionResult.Rejected("Draw a card before using Sapaw.")
        }
        val seat = state.seats.first { it.seatIndex == seatIndex }
        val card = seat.hand.firstOrNull { it.id == cardId }
            ?: return ActionResult.Rejected("Card not found in hand.")

        val targetOwner = state.seats.firstOrNull { s -> s.melds.any { it.id == targetMeldId } }
            ?: return ActionResult.Rejected("Target meld not found.")
        val targetMeld = targetOwner.melds.first { it.id == targetMeldId }

        if (!MeldValidator.canSapaw(card, targetMeld, rules)) {
            return ActionResult.Rejected("${card.shortLabel()} cannot be attached to that meld.")
        }

        val updatedMeld = targetMeld.copy(cards = (targetMeld.cards + card))
        val updatedSeats = state.seats.map { s ->
            when (s.seatIndex) {
                seatIndex -> {
                    val newHand = s.hand.filterNot { it.id == cardId }
                    val newMelds = if (s.seatIndex == targetOwner.seatIndex) {
                        s.melds.map { if (it.id == targetMeldId) updatedMeld else it }
                    } else s.melds
                    s.copy(hand = newHand, melds = newMelds, lastStatusBadge = "Sapaw!")
                }
                targetOwner.seatIndex -> s.copy(
                    melds = s.melds.map { if (it.id == targetMeldId) updatedMeld else it },
                    sapawLockTurns = maxOf(s.sapawLockTurns, rules.gameplay.sapawLocksFightForTurns),
                    lastStatusBadge = "Sapaw'd!",
                )
                else -> s
            }
        }
        val actorAfter = updatedSeats.first { it.seatIndex == seatIndex }
        val nextState = state.copy(
            seats = updatedSeats,
            lastEventMessage = "${seat.displayName} sapaw'd ${card.shortLabel()} onto ${targetOwner.displayName}'s meld!",
        )
        if (actorAfter.hand.isEmpty()) {
            return ActionResult.Valid(settleWin(nextState, seatIndex, WinReason.TONGITS), "TONG-ITS via Sapaw!")
        }
        return ActionResult.Valid(nextState, "Sapaw successful!")
    }

    private fun handleDiscard(state: GameState, seatIndex: Int, cardId: String): ActionResult {
        if (state.activeSeatIndex != seatIndex) return ActionResult.Rejected("Not your turn.")
        if (state.turnSubPhase != TurnSubPhase.MUST_ACT_OR_DISCARD) {
            return ActionResult.Rejected("Draw a card first before discarding.")
        }
        val seat = state.seats.first { it.seatIndex == seatIndex }
        val card = seat.hand.firstOrNull { it.id == cardId }
            ?: return ActionResult.Rejected("Card not in hand.")

        val newHand = seat.hand.filterNot { it.id == cardId }
        val updatedSeats = state.seats.map { s ->
            if (s.seatIndex == seatIndex) {
                s.copy(
                    hand = newHand,
                    sapawLockTurns = (s.sapawLockTurns - 1).coerceAtLeast(0),
                    lastStatusBadge = "Discarded ${card.shortLabel()}",
                )
            } else s
        }
        val stateAfterDiscard = state.copy(
            seats = updatedSeats,
            discardPile = state.discardPile + card,
            discardedHistory = state.discardedHistory + card,
        )

        if (newHand.isEmpty()) {
            return ActionResult.Valid(settleWin(stateAfterDiscard, seatIndex, WinReason.TONGITS), "TONG-ITS!")
        }

        if (stateAfterDiscard.stockPile.isEmpty()) {
            return ActionResult.Valid(settleDeckOut(stateAfterDiscard), "Deck Out — counting points!")
        }

        val nextTurnIdx = (state.activeTurnIndex + 1) % state.turnOrder.size
        val nextSeatIdx = state.turnOrder[nextTurnIdx]
        val nextActorName = updatedSeats.first { it.seatIndex == nextSeatIdx }.displayName

        return ActionResult.Valid(
            stateAfterDiscard.copy(
                activeTurnIndex = nextTurnIdx,
                turnSubPhase = TurnSubPhase.MUST_DRAW,
                turnNumber = state.turnNumber + 1,
                turnSecondsRemaining = rules.gameplay.turnTimerSeconds,
                lastEventMessage = "${seat.displayName} discarded ${card.shortLabel()}. $nextActorName's turn.",
            ),
            "Discarded ${card.shortLabel()}",
        )
    }

    private fun handleFight(state: GameState, seatIndex: Int): ActionResult {
        if (!canDeclareFight(state, seatIndex)) {
            return ActionResult.Rejected("Fight is only available before drawing, with a meld or ≤${rules.gameplay.maxFightPointsThreshold} pts, and not sapaw-locked.")
        }
        val pointsMap = state.seats.associate { it.seatIndex to MeldValidator.calculatePoints(it.hand, rules) }
        val winnerSeat = state.seats.minWith(
            compareBy<PlayerSeat> { pointsMap[it.seatIndex] ?: Int.MAX_VALUE }
                .thenBy { if (it.seatIndex == seatIndex) 0 else 1 }
                .thenBy { state.turnOrder.indexOf(it.seatIndex) }
        ).seatIndex

        val challengerName = state.seats.first { it.seatIndex == seatIndex }.displayName
        val winnerName = state.seats.first { it.seatIndex == winnerSeat }.displayName
        val settled = settleWin(state, winnerSeat, WinReason.FIGHT)
        return ActionResult.Valid(
            settled.copy(
                lastEventMessage = "$challengerName called FIGHT! $winnerName wins with ${pointsMap[winnerSeat]} pts.",
            ),
            "Fight settled!",
        )
    }

    private fun handleDeclareTongits(state: GameState, seatIndex: Int): ActionResult {
        if (state.activeSeatIndex != seatIndex) return ActionResult.Rejected("Not your turn.")
        val seat = state.seats.first { it.seatIndex == seatIndex }
        if (seat.hand.isNotEmpty()) {
            return ActionResult.Rejected("Meld or discard all cards to declare Tong-its.")
        }
        return ActionResult.Valid(settleWin(state, seatIndex, WinReason.TONGITS), "TONG-ITS!")
    }

    private fun handleForfeit(state: GameState, seatIndex: Int): ActionResult {
        val opponent = state.seats.firstOrNull { it.seatIndex != seatIndex }
            ?: return ActionResult.Rejected("No opponent remaining.")
        val settled = settleWin(state, opponent.seatIndex, WinReason.FORFEIT)
        val quitter = state.seats.first { it.seatIndex == seatIndex }.displayName
        return ActionResult.Valid(
            settled.copy(lastEventMessage = "$quitter forfeited. ${opponent.displayName} wins!"),
            "Forfeit settled.",
        )
    }

    private fun settleDeckOut(state: GameState): GameState {
        val pointsMap = state.seats.associate { it.seatIndex to MeldValidator.calculatePoints(it.hand, rules) }
        val winnerSeat = state.seats.minWith(
            compareBy<PlayerSeat> { pointsMap[it.seatIndex] ?: Int.MAX_VALUE }
                .thenBy { state.turnOrder.indexOf(it.seatIndex) }
        ).seatIndex
        return settleWin(state, winnerSeat, WinReason.DECK_OUT)
    }

    fun settleWin(state: GameState, winnerSeatIndex: Int, reason: WinReason): GameState {
        val pointsMap = state.seats.associate { it.seatIndex to MeldValidator.calculatePoints(it.hand, rules) }
        val multiplier = when (reason) {
            WinReason.TONGITS -> rules.gameplay.winByTongitsMultiplier
            WinReason.FIGHT -> rules.gameplay.winByFightMultiplier
            WinReason.DECK_OUT -> rules.gameplay.winByDeckOutMultiplier
            WinReason.FORFEIT -> 1
        }

        val deltas = mutableMapOf<Int, Long>()
        var totalWon = 0L

        state.seats.forEach { seat ->
            if (seat.seatIndex != winnerSeatIndex) {
                // Settlement uses each loser's assigned Taya stake × win multiplier, capped by buy-in
                val rawLoss = (seat.tayaStake * multiplier).coerceAtMost(seat.buyIn)
                val safeLoss = rawLoss.coerceAtMost(seat.coins)
                deltas[seat.seatIndex] = -safeLoss
                totalWon += safeLoss
            }
        }
        deltas[winnerSeatIndex] = totalWon

        val updatedSeats = state.seats.map { seat ->
            val delta = deltas[seat.seatIndex] ?: 0L
            seat.copy(
                coins = (seat.coins + delta).coerceAtLeast(0L),
                lastStatusBadge = if (seat.seatIndex == winnerSeatIndex) "Winner!" else "${pointsMap[seat.seatIndex] ?: 0} pts",
            )
        }
        val winnerName = updatedSeats.first { it.seatIndex == winnerSeatIndex }.displayName
        val summary = when (reason) {
            WinReason.TONGITS -> "$winnerName cleared their hand for TONG-ITS! (x$multiplier Taya)"
            WinReason.FIGHT -> "$winnerName won the FIGHT with ${pointsMap[winnerSeatIndex] ?: 0} points!"
            WinReason.DECK_OUT -> "Stock empty! $winnerName wins with ${pointsMap[winnerSeatIndex] ?: 0} points."
            WinReason.FORFEIT -> "$winnerName wins by forfeit."
        }

        return state.copy(
            phase = GamePhase.ROUND_OVER,
            seats = updatedSeats,
            settlement = RoundSettlement(
                winnerSeatIndex = winnerSeatIndex,
                winReason = reason,
                coinDeltas = deltas,
                remainingPointsBySeat = pointsMap,
                potDistributed = totalWon,
                summary = summary,
            ),
            lastEventMessage = summary,
        )
    }

    private fun firstThreeRankValue(rank: Rank): Int =
        if (rules.aceHighForFirstThree) rank.firstThreeValue else rank.sortOrder

    private fun cardComparatorForFirstThree(): Comparator<Card> = Comparator { a, b ->
        val rankCmp = firstThreeRankValue(a.rank).compareTo(firstThreeRankValue(b.rank))
        if (rankCmp != 0) rankCmp
        else rules.suitStrength(a.suit).compareTo(rules.suitStrength(b.suit))
    }
}
