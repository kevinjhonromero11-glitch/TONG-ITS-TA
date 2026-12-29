package com.example.game.ai

import com.example.game.engine.MeldValidator
import com.example.game.engine.TongitsEngine
import com.example.game.model.AiDifficulty
import com.example.game.model.Card
import com.example.game.model.GameIntent
import com.example.game.model.GameState
import com.example.game.model.TurnSubPhase
import com.example.game.rules.RulesConfig
import kotlin.random.Random

/**
 * Modular Tong-its AI opponent controller.
 * All bots submit standard GameIntents through TongitsEngine validation so no bot can cheat.
 */
class TongitsAi(
    private val engine: TongitsEngine,
    private val rules: RulesConfig = engine.rules,
) {

    fun pickTurnDelayMs(random: Random = Random.Default): Long {
        val min = rules.ai.minDelayMs
        val max = rules.ai.maxDelayMs.coerceAtLeast(min + 1)
        return random.nextLong(min, max + 1)
    }

    fun chooseNextIntent(
        state: GameState,
        seatIndex: Int,
        difficulty: AiDifficulty,
        random: Random = Random.Default,
    ): GameIntent? {
        if (state.activeSeatIndex != seatIndex) return null
        val seat = state.seats.firstOrNull { it.seatIndex == seatIndex } ?: return null

        return when (state.turnSubPhase) {
            TurnSubPhase.MUST_DRAW -> chooseDrawOrFight(state, seatIndex, difficulty, random)
            TurnSubPhase.MUST_ACT_OR_DISCARD -> chooseMeldSapawOrDiscard(state, seatIndex, seat.hand, difficulty, random)
        }
    }

    private fun chooseDrawOrFight(
        state: GameState,
        seatIndex: Int,
        difficulty: AiDifficulty,
        random: Random,
    ): GameIntent {
        val seat = state.seats.first { it.seatIndex == seatIndex }
        val myPoints = MeldValidator.calculatePoints(seat.hand, rules)

        // Hard AI weighs expected value of FIGHT considering Taya stakes and opponent melds
        if (engine.canDeclareFight(state, seatIndex)) {
            when (difficulty) {
                AiDifficulty.EASY -> if (myPoints <= 4 && random.nextDouble() < 0.25) {
                    return GameIntent.DeclareFight(seatIndex)
                }
                AiDifficulty.MEDIUM -> if (myPoints <= 7 && state.stockPile.size < 20) {
                    return GameIntent.DeclareFight(seatIndex)
                }
                AiDifficulty.HARD -> {
                    val estimatedWinProb = estimateFightWinProbability(state, seatIndex, myPoints)
                    val tayaRiskFactor = if (seat.tayaStake >= state.tableConfig.tayaBySeat.lastOrNull() ?: 0L) 0.06 else 0.0
                    if (estimatedWinProb >= (rules.ai.hardFightEvThreshold + tayaRiskFactor)) {
                        return GameIntent.DeclareFight(seatIndex)
                    }
                }
            }
        }

        // Take discard if it completes a meld (Medium/Hard always; Easy sometimes)
        if (engine.canDrawDiscard(state, seatIndex)) {
            val shouldTake = when (difficulty) {
                AiDifficulty.EASY -> random.nextDouble() < 0.65
                AiDifficulty.MEDIUM, AiDifficulty.HARD -> true
            }
            if (shouldTake) return GameIntent.DrawFromDiscard(seatIndex)
        }

        return GameIntent.DrawFromStock(seatIndex)
    }

    private fun chooseMeldSapawOrDiscard(
        state: GameState,
        seatIndex: Int,
        hand: List<Card>,
        difficulty: AiDifficulty,
        random: Random,
    ): GameIntent {
        // 1. Drop valid melds if present
        val meldCandidates = MeldValidator.findCandidateMelds(hand, rules)
        if (meldCandidates.isNotEmpty()) {
            val bestMeld = when (difficulty) {
                AiDifficulty.EASY -> meldCandidates.random(random)
                AiDifficulty.MEDIUM, AiDifficulty.HARD -> meldCandidates.first()
            }
            return GameIntent.DropMeld(seatIndex, bestMeld.map { it.id })
        }

        // 2. Sapaw opportunistically (Hard prioritizes locking opponents with few cards left!)
        if (difficulty != AiDifficulty.EASY || random.nextDouble() < 0.45) {
            val allMelds = state.seats.flatMap { it.melds }
            val sapawOptions = hand.flatMap { card ->
                allMelds.filter { meld -> MeldValidator.canSapaw(card, meld, rules) }
                    .map { meld -> card to meld }
            }
            if (sapawOptions.isNotEmpty()) {
                val chosen = if (difficulty == AiDifficulty.HARD) {
                    sapawOptions.sortedWith(
                        compareBy<Pair<Card, com.example.game.model.Meld>> { pair ->
                            val owner = state.seats.first { it.seatIndex == pair.second.ownerSeatIndex }
                            if (owner.seatIndex == seatIndex) 1 else 0
                        }.thenBy { pair ->
                            state.seats.first { it.seatIndex == pair.second.ownerSeatIndex }.hand.size
                        }.thenByDescending { pair ->
                            rules.pointsFor(pair.first.rank)
                        }
                    ).first()
                } else {
                    sapawOptions.maxByOrNull { rules.pointsFor(it.first.rank) } ?: sapawOptions.first()
                }
                return GameIntent.SapawCard(seatIndex, chosen.first.id, chosen.second.id)
            }
        }

        // 3. Choose card to discard
        val cardToDiscard = when (difficulty) {
            AiDifficulty.EASY -> chooseEasyDiscard(hand, random)
            AiDifficulty.MEDIUM -> chooseMediumDiscard(hand)
            AiDifficulty.HARD -> chooseHardDiscard(state, hand)
        }
        return GameIntent.DiscardCard(seatIndex, cardToDiscard.id)
    }

    private fun chooseEasyDiscard(hand: List<Card>, random: Random): Card {
        return if (random.nextDouble() < rules.ai.easyRandomDiscardChance) {
            hand.random(random)
        } else {
            hand.maxByOrNull { rules.pointsFor(it.rank) } ?: hand.first()
        }
    }

    private fun chooseMediumDiscard(hand: List<Card>): Card {
        val rankCounts = hand.groupingBy { it.rank }.eachCount()
        val suitGroups = hand.groupBy { it.suit }

        return hand.maxByOrNull { card ->
            val pts = rules.pointsFor(card.rank)
            val pairBonus = if ((rankCounts[card.rank] ?: 0) >= 2) -6 else 0
            val runAdjBonus = if ((suitGroups[card.suit] ?: emptyList()).any {
                    kotlin.math.abs(it.rank.sortOrder - card.rank.sortOrder) in 1..2 && it.id != card.id
                }
            ) -4 else 0
            pts + pairBonus + runAdjBonus
        } ?: hand.first()
    }

    private fun chooseHardDiscard(state: GameState, hand: List<Card>): Card {
        val discardedRanks = state.discardedHistory.groupingBy { it.rank }.eachCount()
        val opponentMelds = state.seats
            .filter { it.seatIndex != state.activeSeatIndex }
            .flatMap { it.melds }
        val rankCounts = hand.groupingBy { it.rank }.eachCount()
        val suitGroups = hand.groupBy { it.suit }

        return hand.maxByOrNull { card ->
            val pts = rules.pointsFor(card.rank).toDouble()
            val pairPenalty = if ((rankCounts[card.rank] ?: 0) >= 2) -8.0 else 0.0
            val runPenalty = if ((suitGroups[card.suit] ?: emptyList()).any {
                    kotlin.math.abs(it.rank.sortOrder - card.rank.sortOrder) == 1 && it.id != card.id
                }
            ) -6.0 else 0.0

            // Track discards: safer to throw ranks already discarded often (dead ranks)
            val deadSafetyBonus = (discardedRanks[card.rank] ?: 0) * 2.5

            // Avoid feeding opponents' open melds (sapaw risk)
            val feedsOpponentPenalty = if (opponentMelds.any { MeldValidator.canSapaw(card, it, rules) }) -12.0 else 0.0

            pts + pairPenalty + runPenalty + deadSafetyBonus + feedsOpponentPenalty
        } ?: hand.first()
    }

    private fun estimateFightWinProbability(state: GameState, mySeatIndex: Int, myPoints: Int): Double {
        val opponents = state.seats.filter { it.seatIndex != mySeatIndex }
        val avgOpponentEstimatedPoints = opponents.map { opp ->
            // Estimate opponent unmelded points based on remaining hand size & average card weight (6.1)
            opp.hand.size * 5.8 - (opp.melds.size * 2.0)
        }.average()

        val diff = avgOpponentEstimatedPoints - myPoints
        return when {
            myPoints <= 3 -> 0.88
            myPoints <= 6 && diff >= 6 -> 0.78
            diff >= 10 -> 0.70
            diff >= 6 -> 0.60
            else -> 0.35
        }
    }
}
