package com.example.game.engine

import com.example.game.model.Card
import com.example.game.model.Meld
import com.example.game.model.MeldType
import com.example.game.rules.RulesConfig

object MeldValidator {

    fun classifyMeld(cards: List<Card>, rules: RulesConfig = RulesConfig.default()): MeldType? {
        if (cards.size < rules.gameplay.minMeldSize) return null
        if (cards.map { it.id }.distinct().size != cards.size) return null

        if (rules.gameplay.allowSets && isValidSet(cards, rules)) return MeldType.SET
        if (rules.gameplay.allowRuns && isValidRun(cards, rules)) return MeldType.RUN
        return null
    }

    fun isValidSet(cards: List<Card>, rules: RulesConfig = RulesConfig.default()): Boolean {
        if (cards.size < rules.gameplay.minMeldSize || cards.size > 4) return false
        val firstRank = cards.first().rank
        val uniqueSuits = cards.map { it.suit }.toSet()
        return cards.all { it.rank == firstRank } && uniqueSuits.size == cards.size
    }

    fun isValidRun(cards: List<Card>, rules: RulesConfig = RulesConfig.default()): Boolean {
        if (cards.size < rules.gameplay.minMeldSize) return false
        val firstSuit = cards.first().suit
        if (!cards.all { it.suit == firstSuit }) return false

        val sorted = cards.map { it.rank.sortOrder }.sorted()
        return sorted.zipWithNext().all { (a, b) -> b == a + 1 }
    }

    fun canSapaw(card: Card, meld: Meld, rules: RulesConfig = RulesConfig.default()): Boolean {
        if (!rules.gameplay.allowSapaw) return false
        if (meld.cards.any { it.id == card.id }) return false
        val combined = meld.cards + card
        return when (meld.type) {
            MeldType.SET -> isValidSet(combined, rules)
            MeldType.RUN -> isValidRun(combined, rules)
        }
    }

    fun findCandidateMelds(hand: List<Card>, rules: RulesConfig = RulesConfig.default()): List<List<Card>> {
        val candidates = mutableListOf<List<Card>>()

        if (rules.gameplay.allowSets) {
            hand.groupBy { it.rank }.values
                .filter { it.size >= rules.gameplay.minMeldSize }
                .forEach { group -> candidates.add(group.sortedBy { it.suit.ordinal }) }
        }

        if (rules.gameplay.allowRuns) {
            hand.groupBy { it.suit }.values.forEach { suitCards ->
                val sorted = suitCards.sortedBy { it.rank.sortOrder }
                var run = mutableListOf<Card>()
                for (card in sorted) {
                    if (run.isEmpty() || card.rank.sortOrder == run.last().rank.sortOrder + 1) {
                        run.add(card)
                    } else if (card.rank.sortOrder != run.last().rank.sortOrder) {
                        if (run.size >= rules.gameplay.minMeldSize) candidates.add(run.toList())
                        run = mutableListOf(card)
                    }
                }
                if (run.size >= rules.gameplay.minMeldSize) candidates.add(run.toList())
            }
        }

        // Prefer melds that remove the most deadwood points
        return candidates.sortedByDescending { meld ->
            meld.sumOf { rules.pointsFor(it.rank) }
        }
    }

    fun findDisjointBestMelds(hand: List<Card>, rules: RulesConfig = RulesConfig.default()): List<List<Card>> {
        val usedIds = mutableSetOf<String>()
        val chosen = mutableListOf<List<Card>>()
        val remaining = hand.toMutableList()

        while (true) {
            val best = findCandidateMelds(remaining.filter { it.id !in usedIds }, rules).firstOrNull()
                ?: break
            chosen.add(best)
            best.forEach { usedIds.add(it.id) }
        }
        return chosen
    }

    fun canFormMeldWithCard(hand: List<Card>, card: Card, rules: RulesConfig = RulesConfig.default()): Boolean {
        val combined = hand + card
        return findCandidateMelds(combined, rules).any { meld -> meld.any { it.id == card.id } }
    }

    fun calculatePoints(cards: List<Card>, rules: RulesConfig = RulesConfig.default()): Int =
        cards.sumOf { rules.pointsFor(it.rank) }

    fun sortHandGrouped(hand: List<Card>, rules: RulesConfig = RulesConfig.default()): List<Card> {
        val melds = findDisjointBestMelds(hand, rules)
        val meldedIds = melds.flatten().map { it.id }.toSet()
        val leftover = hand.filter { it.id !in meldedIds }
            .sortedWith(compareBy({ it.suit.ordinal }, { it.rank.sortOrder }))
        return melds.flatten() + leftover
    }

    fun sortHandBySuit(hand: List<Card>): List<Card> =
        hand.sortedWith(compareBy({ it.suit.ordinal }, { it.rank.sortOrder }))

    fun sortHandByRank(hand: List<Card>): List<Card> =
        hand.sortedWith(compareBy({ it.rank.sortOrder }, { it.suit.ordinal }))
}
