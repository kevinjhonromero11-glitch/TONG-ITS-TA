package com.example.game.rules

import android.content.Context
import com.example.game.model.Rank
import com.example.game.model.Suit
import com.example.game.model.TableConfig
import org.json.JSONObject

data class EconomyConfig(
    val startingCoins: Long = 5_000_000L,
    val minBuyIn: Long = 1_000_000L,
    val maxBuyIn: Long = 10_000_000L,
    val referralRewardCoins: Long = 1_000_000L,
    val inviteeBonusCoins: Long = 500_000L,
    val virtualOnly: Boolean = true,
)

data class GameplayConfig(
    val minPlayers: Int = 2,
    val maxPlayers: Int = 4,
    val handSize: Int = 12,
    val dealerExtraCards: Int = 1,
    val minMeldSize: Int = 3,
    val allowSets: Boolean = true,
    val allowRuns: Boolean = true,
    val allowSapaw: Boolean = true,
    val sapawLocksFightForTurns: Int = 1,
    val maxFightPointsThreshold: Int = 15,
    val turnTimerSeconds: Int = 25,
    val reconnectWindowSeconds: Int = 60,
    val allowAutoPlayAfterDisconnect: Boolean = true,
    val winByTongitsMultiplier: Int = 2,
    val winByFightMultiplier: Int = 1,
    val winByDeckOutMultiplier: Int = 1,
)

data class AiConfig(
    val minDelayMs: Long = 600L,
    val maxDelayMs: Long = 1800L,
    val easyRandomDiscardChance: Double = 0.45,
    val mediumSafeDiscardWeight: Double = 0.75,
    val hardFightEvThreshold: Double = 0.58,
)

data class RulesConfig(
    val version: String = "1.0.0",
    val economy: EconomyConfig = EconomyConfig(),
    val tableStakes: List<TableConfig> = defaultTableStakes(),
    val firstThreeSuitOrder: List<Suit> = listOf(Suit.CLUBS, Suit.DIAMONDS, Suit.HEARTS, Suit.SPADES),
    val aceHighForFirstThree: Boolean = true,
    val rankPoints: Map<Rank, Int> = Rank.entries.associateWith { it.defaultPoints },
    val gameplay: GameplayConfig = GameplayConfig(),
    val ai: AiConfig = AiConfig(),
    val profanityWords: Set<String> = setOf("gago", "puta", "tanga", "bobo", "ulol", "damn", "fuck", "shit", "bitch"),
) {
    fun pointsFor(rank: Rank): Int = rankPoints[rank] ?: rank.defaultPoints

    fun suitStrength(suit: Suit): Int = firstThreeSuitOrder.indexOf(suit).takeIf { it >= 0 } ?: suit.ordinal

    fun containsProfanity(input: String): Boolean {
        val normalized = input.lowercase().replace(Regex("[^a-z0-9]"), " ")
        return profanityWords.any { word ->
            Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(normalized) ||
                normalized.replace(" ", "").contains(word)
        }
    }

    fun validateDisplayName(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.length < 2 -> "Display name must be at least 2 characters."
            trimmed.length > 16 -> "Display name must be 16 characters or fewer."
            containsProfanity(trimmed) -> "Please pick a friendly family-safe display name."
            else -> null
        }
    }

    companion object {
        fun defaultTableStakes(): List<TableConfig> = listOf(
            TableConfig(
                tableId = "barkada",
                tableName = "Barkada Table",
                stakePerPoint = 10_000L,
                tayaBySeat = listOf(100_000L, 150_000L, 200_000L, 250_000L),
                minBuyIn = 1_000_000L,
                maxBuyIn = 3_000_000L,
            ),
            TableConfig(
                tableId = "dalampasigan",
                tableName = "Dalampasigan",
                stakePerPoint = 25_000L,
                tayaBySeat = listOf(200_000L, 300_000L, 400_000L, 500_000L),
                minBuyIn = 2_000_000L,
                maxBuyIn = 6_000_000L,
            ),
            TableConfig(
                tableId = "alta_mesa",
                tableName = "Alta Mesa",
                stakePerPoint = 50_000L,
                tayaBySeat = listOf(400_000L, 600_000L, 800_000L, 1_000_000L),
                minBuyIn = 5_000_000L,
                maxBuyIn = 10_000_000L,
            ),
        )

        fun default(): RulesConfig = RulesConfig()

        fun fromAssets(context: Context): RulesConfig = runCatching {
            val raw = context.assets.open("rules.json").bufferedReader().use { it.readText() }
            fromJson(raw)
        }.getOrDefault(default())

        fun fromJson(jsonText: String): RulesConfig {
            val root = JSONObject(jsonText)
            val econ = root.optJSONObject("economy")
            val economy = EconomyConfig(
                startingCoins = econ?.optLong("startingCoins", 5_000_000L) ?: 5_000_000L,
                minBuyIn = econ?.optLong("minBuyIn", 1_000_000L) ?: 1_000_000L,
                maxBuyIn = econ?.optLong("maxBuyIn", 10_000_000L) ?: 10_000_000L,
                referralRewardCoins = econ?.optLong("referralRewardCoins", 1_000_000L) ?: 1_000_000L,
                inviteeBonusCoins = econ?.optLong("inviteeBonusCoins", 500_000L) ?: 500_000L,
                virtualOnly = econ?.optBoolean("virtualOnly", true) ?: true,
            )

            val tablesArr = root.optJSONArray("tableStakes")
            val tables = buildList {
                if (tablesArr != null) {
                    for (i in 0 until tablesArr.length()) {
                        val obj = tablesArr.getJSONObject(i)
                        val tayaArr = obj.optJSONArray("tayaBySeat")
                        val taya = buildList {
                            if (tayaArr != null) {
                                for (j in 0 until tayaArr.length()) add(tayaArr.getLong(j))
                            }
                        }.ifEmpty { listOf(100_000L, 150_000L, 200_000L, 250_000L) }
                        add(
                            TableConfig(
                                tableId = obj.getString("id"),
                                tableName = obj.getString("label"),
                                stakePerPoint = obj.getLong("stakePerPoint"),
                                tayaBySeat = taya,
                                minBuyIn = obj.getLong("minBuyIn"),
                                maxBuyIn = obj.getLong("maxBuyIn"),
                            )
                        )
                    }
                }
            }.ifEmpty { defaultTableStakes() }

            val deckObj = root.optJSONObject("deck")
            val suitOrderArr = deckObj?.optJSONArray("firstThreeSuitOrder")
            val suitOrder = buildList {
                if (suitOrderArr != null) {
                    for (i in 0 until suitOrderArr.length()) {
                        val name = suitOrderArr.getString(i)
                        Suit.entries.firstOrNull { it.name == name }?.let(::add)
                    }
                }
            }.ifEmpty { listOf(Suit.CLUBS, Suit.DIAMONDS, Suit.HEARTS, Suit.SPADES) }

            val rankPtsObj = deckObj?.optJSONObject("rankPoints")
            val rankPoints = Rank.entries.associateWith { rank ->
                rankPtsObj?.optInt(rank.name, rank.defaultPoints) ?: rank.defaultPoints
            }

            val gp = root.optJSONObject("gameplay")
            val gameplay = GameplayConfig(
                minPlayers = gp?.optInt("minPlayers", 2) ?: 2,
                maxPlayers = gp?.optInt("maxPlayers", 4) ?: 4,
                handSize = gp?.optInt("handSize", 12) ?: 12,
                dealerExtraCards = gp?.optInt("dealerExtraCards", 1) ?: 1,
                minMeldSize = gp?.optInt("minMeldSize", 3) ?: 3,
                allowSets = gp?.optBoolean("allowSets", true) ?: true,
                allowRuns = gp?.optBoolean("allowRuns", true) ?: true,
                allowSapaw = gp?.optBoolean("allowSapaw", true) ?: true,
                sapawLocksFightForTurns = gp?.optInt("sapawLocksFightForTurns", 1) ?: 1,
                maxFightPointsThreshold = gp?.optInt("maxFightPointsThreshold", 15) ?: 15,
                turnTimerSeconds = gp?.optInt("turnTimerSeconds", 25) ?: 25,
                reconnectWindowSeconds = gp?.optInt("reconnectWindowSeconds", 60) ?: 60,
                allowAutoPlayAfterDisconnect = gp?.optBoolean("allowAutoPlayAfterDisconnect", true) ?: true,
                winByTongitsMultiplier = gp?.optInt("winByTongitsMultiplier", 2) ?: 2,
                winByFightMultiplier = gp?.optInt("winByFightMultiplier", 1) ?: 1,
                winByDeckOutMultiplier = gp?.optInt("winByDeckOutMultiplier", 1) ?: 1,
            )

            val aiObj = root.optJSONObject("ai")
            val ai = AiConfig(
                minDelayMs = aiObj?.optLong("minDelayMs", 600L) ?: 600L,
                maxDelayMs = aiObj?.optLong("maxDelayMs", 1800L) ?: 1800L,
                easyRandomDiscardChance = aiObj?.optDouble("easyRandomDiscardChance", 0.45) ?: 0.45,
                mediumSafeDiscardWeight = aiObj?.optDouble("mediumSafeDiscardWeight", 0.75) ?: 0.75,
                hardFightEvThreshold = aiObj?.optDouble("hardFightEvThreshold", 0.58) ?: 0.58,
            )

            val profArr = root.optJSONArray("profanityFilter")
            val profanity = buildSet {
                if (profArr != null) {
                    for (i in 0 until profArr.length()) add(profArr.getString(i).lowercase())
                }
            }.ifEmpty { default().profanityWords }

            return RulesConfig(
                version = root.optString("version", "1.0.0"),
                economy = economy,
                tableStakes = tables,
                firstThreeSuitOrder = suitOrder,
                aceHighForFirstThree = deckObj?.optBoolean("aceHighForFirstThree", true) ?: true,
                rankPoints = rankPoints,
                gameplay = gameplay,
                ai = ai,
                profanityWords = profanity,
            )
        }
    }
}
