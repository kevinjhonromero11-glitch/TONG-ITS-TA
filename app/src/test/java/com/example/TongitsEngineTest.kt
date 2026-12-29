package com.example

import com.example.game.ai.TongitsAi
import com.example.game.engine.MeldValidator
import com.example.game.engine.TongitsEngine
import com.example.game.model.ActionResult
import com.example.game.model.AiDifficulty
import com.example.game.model.Card
import com.example.game.model.GameIntent
import com.example.game.model.GameMode
import com.example.game.model.GamePhase
import com.example.game.model.Meld
import com.example.game.model.MeldType
import com.example.game.model.PlayerSeat
import com.example.game.model.Rank
import com.example.game.model.Suit
import com.example.game.model.TurnSubPhase
import com.example.game.model.WinReason
import com.example.game.rules.RulesConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TongitsEngineTest {

    private val rules = RulesConfig.default()
    private val engine = TongitsEngine(rules)

    private fun seat(
        idx: Int,
        name: String = "Player$idx",
        coins: Long = 5_000_000L,
        buyIn: Long = 2_000_000L,
        isHuman: Boolean = idx == 0,
        difficulty: AiDifficulty? = if (idx == 0) null else AiDifficulty.MEDIUM,
    ) = PlayerSeat(
        seatIndex = idx,
        playerId = "p$idx",
        displayName = name,
        avatarKey = "lola",
        isHuman = isHuman,
        difficulty = difficulty,
        coins = coins,
        buyIn = buyIn,
    )

    @Test
    fun `valid set and run classification`() {
        val validSet = listOf(
            Card(Suit.CLUBS, Rank.SEVEN),
            Card(Suit.HEARTS, Rank.SEVEN),
            Card(Suit.SPADES, Rank.SEVEN),
        )
        assertEquals(MeldType.SET, MeldValidator.classifyMeld(validSet, rules))

        val validRun = listOf(
            Card(Suit.HEARTS, Rank.FOUR),
            Card(Suit.HEARTS, Rank.FIVE),
            Card(Suit.HEARTS, Rank.SIX),
        )
        assertEquals(MeldType.RUN, MeldValidator.classifyMeld(validRun, rules))

        val mixedSuitRun = listOf(
            Card(Suit.HEARTS, Rank.FOUR),
            Card(Suit.CLUBS, Rank.FIVE),
            Card(Suit.HEARTS, Rank.SIX),
        )
        assertNull(MeldValidator.classifyMeld(mixedSuitRun, rules))

        val duplicateRankSet = listOf(
            Card(Suit.CLUBS, Rank.SEVEN),
            Card(Suit.CLUBS, Rank.SEVEN),
            Card(Suit.HEARTS, Rank.SEVEN),
        )
        assertNull(MeldValidator.classifyMeld(duplicateRankSet, rules))
    }

    @Test
    fun `sapaw validates matching extensions only`() {
        val runMeld = Meld(
            id = "m1",
            ownerSeatIndex = 1,
            type = MeldType.RUN,
            cards = listOf(
                Card(Suit.SPADES, Rank.FOUR),
                Card(Suit.SPADES, Rank.FIVE),
                Card(Suit.SPADES, Rank.SIX),
            ),
        )
        assertTrue(MeldValidator.canSapaw(Card(Suit.SPADES, Rank.SEVEN), runMeld, rules))
        assertTrue(MeldValidator.canSapaw(Card(Suit.SPADES, Rank.THREE), runMeld, rules))
        assertFalse(MeldValidator.canSapaw(Card(Suit.HEARTS, Rank.SEVEN), runMeld, rules))
        assertFalse(MeldValidator.canSapaw(Card(Suit.SPADES, Rank.NINE), runMeld, rules))

        val setMeld = Meld(
            id = "m2",
            ownerSeatIndex = 1,
            type = MeldType.SET,
            cards = listOf(
                Card(Suit.CLUBS, Rank.KING),
                Card(Suit.DIAMONDS, Rank.KING),
                Card(Suit.HEARTS, Rank.KING),
            ),
        )
        assertTrue(MeldValidator.canSapaw(Card(Suit.SPADES, Rank.KING), setMeld, rules))
        assertFalse(MeldValidator.canSapaw(Card(Suit.CLUBS, Rank.KING), setMeld, rules))
    }

    @Test
    fun `first three assigns turn order and distinct taya stakes`() {
        val table = rules.tableStakes.first()
        val initial = engine.createInitialGame(
            mode = GameMode.PRACTICE_AI,
            tableConfig = table,
            seats = listOf(seat(0), seat(1), seat(2)),
        )
        val afterFirstThree = engine.runFirstThree(initial, Random(42))
        val res = afterFirstThree.firstThreeResult
        assertNotNull(res)
        assertEquals(3, res!!.draws.size)
        assertEquals(3, res.turnOrder.size)
        assertEquals(res.winningSeatIndex, res.turnOrder.first())

        val assignedTayas = afterFirstThree.seats.map { it.tayaStake }.toSet()
        assertEquals(3, assignedTayas.size)
        assertEquals(table.tayaBySeat.first(), afterFirstThree.seats.first { it.seatIndex == res.winningSeatIndex }.tayaStake)
    }

    @Test
    fun `tongits win clears hand and settles coins using taya stakes`() {
        val table = rules.tableStakes.first()
        val base = engine.createInitialGame(GameMode.PRACTICE_AI, table, listOf(seat(0), seat(1)))
        val winningMeld = listOf(
            Card(Suit.CLUBS, Rank.ACE),
            Card(Suit.DIAMONDS, Rank.ACE),
            Card(Suit.HEARTS, Rank.ACE),
        )
        val state = base.copy(
            phase = GamePhase.PLAYING,
            turnSubPhase = TurnSubPhase.MUST_ACT_OR_DISCARD,
            turnOrder = listOf(0, 1),
            activeTurnIndex = 0,
            seats = listOf(
                base.seats[0].copy(hand = winningMeld, tayaStake = 100_000L),
                base.seats[1].copy(hand = listOf(Card(Suit.SPADES, Rank.KING)), tayaStake = 150_000L),
            ),
        )

        val result = engine.applyIntent(state, GameIntent.DropMeld(0, winningMeld.map { it.id }))
        assertTrue(result is ActionResult.Valid)
        val settledState = (result as ActionResult.Valid).newState
        assertEquals(GamePhase.ROUND_OVER, settledState.phase)
        assertEquals(WinReason.TONGITS, settledState.settlement?.winReason)
        assertEquals(0, settledState.settlement?.winnerSeatIndex)
        assertEquals(300_000L, settledState.settlement?.coinDeltas?.get(0)) // 150k * 2
        assertEquals(-300_000L, settledState.settlement?.coinDeltas?.get(1))
    }

    @Test
    fun `sapaw locks target owner from calling fight on their turn`() {
        val table = rules.tableStakes.first()
        val meld = Meld(
            id = "m_opp",
            ownerSeatIndex = 1,
            type = MeldType.SET,
            cards = listOf(
                Card(Suit.CLUBS, Rank.EIGHT),
                Card(Suit.DIAMONDS, Rank.EIGHT),
                Card(Suit.HEARTS, Rank.EIGHT),
            ),
        )
        val state = engine.createInitialGame(GameMode.PRACTICE_AI, table, listOf(seat(0), seat(1))).copy(
            phase = GamePhase.PLAYING,
            turnSubPhase = TurnSubPhase.MUST_ACT_OR_DISCARD,
            turnOrder = listOf(0, 1),
            activeTurnIndex = 0,
            stockPile = listOf(Card(Suit.CLUBS, Rank.TWO)),
            seats = listOf(
                seat(0).copy(hand = listOf(Card(Suit.SPADES, Rank.EIGHT), Card(Suit.HEARTS, Rank.TWO))),
                seat(1).copy(hand = listOf(Card(Suit.DIAMONDS, Rank.THREE)), melds = listOf(meld)),
            ),
        )

        val afterSapaw = (engine.applyIntent(state, GameIntent.SapawCard(0, Card(Suit.SPADES, Rank.EIGHT).id, "m_opp")) as ActionResult.Valid).newState
        assertTrue(afterSapaw.seats[1].sapawLockTurns > 0)
        val afterDiscard = (engine.applyIntent(afterSapaw, GameIntent.DiscardCard(0, Card(Suit.HEARTS, Rank.TWO).id)) as ActionResult.Valid).newState
        assertFalse(engine.canDeclareFight(afterDiscard, 1))
    }

    @Test
    fun `all ai difficulties emit valid engine intents`() {
        val ai = TongitsAi(engine)
        val table = rules.tableStakes.first()
        AiDifficulty.entries.forEach { diff ->
            val initial = engine.createInitialGame(
                mode = GameMode.PRACTICE_AI,
                tableConfig = table,
                seats = listOf(seat(0, isHuman = false, difficulty = diff), seat(1, isHuman = false, difficulty = diff)),
            )
            var state = engine.dealRound(engine.runFirstThree(initial, Random(7)), Random(7))
            var steps = 0
            while (state.phase == GamePhase.PLAYING && steps < 40) {
                val intent = ai.chooseNextIntent(state, state.activeSeatIndex, diff, Random(steps))
                assertNotNull(intent)
                val result = engine.applyIntent(state, intent!!)
                assertTrue("AI $diff produced illegal intent: $intent -> $result", result is ActionResult.Valid)
                state = (result as ActionResult.Valid).newState
                steps++
            }
        }
    }

    @Test
    fun `display name validator enforces length and profanity filter`() {
        assertNotNull(rules.validateDisplayName("A"))
        assertNotNull(rules.validateDisplayName("ThisNameIsWayTooLongForTable"))
        assertNotNull(rules.validateDisplayName("gagoplayer"))
        assertNull(rules.validateDisplayName("AteJoy_88"))
    }
}
