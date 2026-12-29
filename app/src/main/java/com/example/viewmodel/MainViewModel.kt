package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.CardSound
import com.example.audio.CardSoundEffects
import com.example.data.GameRoom
import com.example.data.ReferralRecord
import com.example.data.TongitsRepository
import com.example.data.UserProfile
import com.example.game.ai.TongitsAi
import com.example.game.engine.MeldValidator
import com.example.game.engine.TongitsEngine
import com.example.game.model.ActionResult
import com.example.game.model.AiDifficulty
import com.example.game.model.Card
import com.example.game.model.ConnectionStatus
import com.example.game.model.GameIntent
import com.example.game.model.GameMode
import com.example.game.model.GamePhase
import com.example.game.model.GameState
import com.example.game.model.PlayerSeat
import com.example.game.model.TableConfig
import com.example.game.model.WinReason
import com.example.game.rules.RulesConfig
import com.example.network.LanGameAdapter
import com.example.network.LanHostStatus
import com.example.ui.components.CardFxEvent
import com.example.ui.components.CardFxKind
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class SortMode { SUIT, RANK, GROUP }

class MainViewModel(
    private val repository: TongitsRepository,
    val currentUserId: String,
    val rules: RulesConfig = RulesConfig.default(),
    private val initialFallbackName: String = "Player",
) : ViewModel() {

    val engine = TongitsEngine(rules)
    private val ai = TongitsAi(engine, rules)
    val lanAdapter = LanGameAdapter()

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Profile observe error", fsErr ?: error)
            emit(UiState.Error((fsErr ?: error).message ?: "Could not load profile."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val referralsState: StateFlow<UiState<List<ReferralRecord>>> = repository.observeReferrals(currentUserId)
        .map<List<ReferralRecord>, UiState<List<ReferralRecord>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Referrals observe error", fsErr ?: error)
            emit(UiState.Error((fsErr ?: error).message ?: "Could not load referrals."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val roomsState: StateFlow<UiState<List<GameRoom>>> = repository.observeMyRooms(currentUserId)
        .map<List<GameRoom>, UiState<List<GameRoom>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Rooms observe error", fsErr ?: error)
            emit(UiState.Error((fsErr ?: error).message ?: "Could not load rooms."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val lanStatus: StateFlow<LanHostStatus> = lanAdapter.status

    private val _gameState = MutableStateFlow<GameState?>(null)
    val gameState: StateFlow<GameState?> = _gameState.asStateFlow()

    private val _selectedCardIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedCardIds: StateFlow<Set<String>> = _selectedCardIds.asStateFlow()

    private val _sortMode = MutableStateFlow(SortMode.SUIT)
    val sortMode: StateFlow<SortMode> = _sortMode.asStateFlow()

    private val _reducedMotion = MutableStateFlow(false)
    val reducedMotion: StateFlow<Boolean> = _reducedMotion.asStateFlow()

    private val _soundEnabled = MutableStateFlow(true)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()

    private val _fxEvent = MutableStateFlow<CardFxEvent?>(null)
    val fxEvent: StateFlow<CardFxEvent?> = _fxEvent.asStateFlow()

    private var fxCounter = 0L

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _activeOnlineRoom = MutableStateFlow<GameRoom?>(null)
    val activeOnlineRoom: StateFlow<GameRoom?> = _activeOnlineRoom.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var botTurnJob: Job? = null
    private var timerJob: Job? = null
    private var recordedRoundId: String? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialFallbackName, rules)
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun setReducedMotion(enabled: Boolean) {
        _reducedMotion.value = enabled
    }

    fun setSoundEnabled(enabled: Boolean) {
        _soundEnabled.value = enabled
        CardSoundEffects.enabled = enabled
    }

    private fun triggerFx(kind: CardFxKind) {
        fxCounter += 1L
        _fxEvent.value = CardFxEvent(id = fxCounter, kind = kind)
    }

    fun currentProfileOrFallback(): UserProfile {
        val loaded = (profileState.value as? UiState.Success)?.data
        return loaded ?: UserProfile(
            id = currentUserId,
            userId = currentUserId,
            displayName = initialFallbackName.take(16).ifBlank { "Player" },
            avatarKey = "kuya",
            coins = rules.economy.startingCoins,
            referralCode = TongitsRepository.generateReferralCode(currentUserId),
            profileCompleted = false,
        )
    }

    fun saveProfile(
        displayName: String,
        avatarKey: String,
        avatarUri: String?,
        referredBy: String?,
        onSaved: () -> Unit = {},
    ) {
        val validationError = rules.validateDisplayName(displayName)
        if (validationError != null) {
            _toastMessage.value = validationError
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateProfileSetup(currentUserId, displayName, avatarKey, avatarUri, referredBy)
            _isBusy.value = false
            result.onSuccess {
                _toastMessage.value = "Profile saved!"
                onSaved()
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to save profile."
            }
        }
    }

    fun startPracticeGame(
        tableConfig: TableConfig,
        buyIn: Long,
        botCount: Int,
        difficulty: AiDifficulty,
        mode: GameMode = GameMode.PRACTICE_AI,
        roomCode: String? = null,
        connectionStatus: ConnectionStatus = ConnectionStatus.LOCAL,
    ) {
        val profile = currentProfileOrFallback()
        val safeBuyIn = buyIn.coerceIn(
            tableConfig.minBuyIn.coerceAtMost(profile.coins.coerceAtLeast(tableConfig.minBuyIn)),
            tableConfig.maxBuyIn.coerceAtMost(profile.coins.coerceAtLeast(tableConfig.minBuyIn)),
        )
        val clampedBots = botCount.coerceIn(1, 3)

        val botRoster = listOf(
            Triple("Lola Nena", "lola", difficulty),
            Triple("Kuya Marco", "kuya", difficulty),
            Triple("Ate Joy", "ate", difficulty),
        )

        val seats = buildList {
            add(
                PlayerSeat(
                    seatIndex = 0,
                    playerId = currentUserId,
                    displayName = profile.displayName.ifBlank { "You" },
                    avatarKey = profile.avatarKey,
                    avatarUrl = profile.avatarUri,
                    isHuman = true,
                    coins = profile.coins,
                    buyIn = safeBuyIn,
                )
            )
            for (i in 0 until clampedBots) {
                val (name, avatar, diff) = botRoster[i]
                add(
                    PlayerSeat(
                        seatIndex = i + 1,
                        playerId = "bot_${i + 1}",
                        displayName = name,
                        avatarKey = avatar,
                        isHuman = false,
                        difficulty = diff,
                        coins = (tableConfig.maxBuyIn * 2).coerceAtLeast(5_000_000L),
                        buyIn = safeBuyIn,
                    )
                )
            }
        }

        val initial = engine.createInitialGame(
            mode = mode,
            tableConfig = tableConfig,
            seats = seats,
            roomCode = roomCode,
            connectionStatus = connectionStatus,
            roundNumber = (_gameState.value?.roundNumber ?: 0) + 1,
        )
        val withFirstThree = engine.runFirstThree(initial)
        _selectedCardIds.value = emptySet()
        recordedRoundId = null
        _gameState.value = withFirstThree
        cancelLoops()
    }

    fun startRoundAfterFirstThree() {
        val current = _gameState.value ?: return
        val dealt = engine.dealRound(current)
        _selectedCardIds.value = emptySet()
        _gameState.value = dealt
        startTurnTimer()
        maybeRunBotTurn()
    }

    fun reRollFirstThree() {
        val current = _gameState.value ?: return
        _gameState.value = engine.runFirstThree(current)
    }

    fun playAgainSameTable() {
        val current = _gameState.value ?: return
        startPracticeGame(
            tableConfig = current.tableConfig,
            buyIn = current.seats.firstOrNull { it.isHuman }?.buyIn ?: current.tableConfig.minBuyIn,
            botCount = (current.seats.size - 1).coerceIn(1, 3),
            difficulty = current.seats.firstOrNull { !it.isHuman }?.difficulty ?: AiDifficulty.MEDIUM,
            mode = current.mode,
            roomCode = current.roomCode,
            connectionStatus = current.connectionStatus,
        )
    }

    fun onHandCardTapped(card: Card) {
        val state = _gameState.value ?: return
        val selected = _selectedCardIds.value.toMutableSet()

        if (card.id in selected) {
            // Double-tap selected card to discard if it's our turn to discard
            if (selected.size == 1 &&
                state.phase == GamePhase.PLAYING &&
                state.activeSeatIndex == 0 &&
                state.turnSubPhase == com.example.game.model.TurnSubPhase.MUST_ACT_OR_DISCARD
            ) {
                dispatchIntent(GameIntent.DiscardCard(0, card.id))
                return
            }
            selected.remove(card.id)
        } else {
            selected.add(card.id)
            CardSoundEffects.play(CardSound.SELECT)
        }
        _selectedCardIds.value = selected
    }

    fun clearSelection() {
        _selectedCardIds.value = emptySet()
    }

    fun drawFromStock() = dispatchIntent(GameIntent.DrawFromStock(0))

    fun drawFromDiscard() = dispatchIntent(GameIntent.DrawFromDiscard(0))

    fun dropSelectedMeld() {
        val state = _gameState.value ?: return
        val selected = _selectedCardIds.value.toList()
        if (selected.size >= rules.gameplay.minMeldSize) {
            dispatchIntent(GameIntent.DropMeld(0, selected))
            return
        }
        // Smart convenience: if user taps DROP with <3 selected, try best auto-detected meld!
        val hand = state.seats.firstOrNull { it.seatIndex == 0 }?.hand ?: return
        val candidate = MeldValidator.findCandidateMelds(hand, rules).firstOrNull()
        if (candidate != null) {
            dispatchIntent(GameIntent.DropMeld(0, candidate.map { it.id }))
        } else {
            _toastMessage.value = "Select 3+ cards for a set or suited run to drop."
        }
    }

    fun trySapawSelectedOrAuto() {
        val state = _gameState.value ?: return
        val human = state.seats.firstOrNull { it.seatIndex == 0 } ?: return
        val allMelds = state.seats.flatMap { it.melds }
        if (allMelds.isEmpty()) {
            _toastMessage.value = "No exposed melds on the table yet."
            return
        }
        val selectedCards = if (_selectedCardIds.value.isNotEmpty()) {
            human.hand.filter { it.id in _selectedCardIds.value }
        } else human.hand

        for (card in selectedCards) {
            val matchingMeld = allMelds.firstOrNull { MeldValidator.canSapaw(card, it, rules) }
            if (matchingMeld != null) {
                dispatchIntent(GameIntent.SapawCard(0, card.id, matchingMeld.id))
                return
            }
        }
        _toastMessage.value = "No selected card can sapaw an exposed meld."
    }

    fun sapawOntoMeld(targetMeldId: String) {
        val state = _gameState.value ?: return
        val human = state.seats.firstOrNull { it.seatIndex == 0 } ?: return
        val cardId = _selectedCardIds.value.firstOrNull()
            ?: human.hand.firstOrNull { card ->
                val meld = state.seats.flatMap { it.melds }.firstOrNull { it.id == targetMeldId }
                meld != null && MeldValidator.canSapaw(card, meld, rules)
            }?.id
        if (cardId != null) {
            dispatchIntent(GameIntent.SapawCard(0, cardId, targetMeldId))
        } else {
            _toastMessage.value = "Select a matching card to sapaw onto that meld."
        }
    }

    fun declareFight() = dispatchIntent(GameIntent.DeclareFight(0))

    fun groupHand() {
        val state = _gameState.value ?: return
        val updatedSeats = state.seats.map { seat ->
            if (seat.seatIndex == 0) seat.copy(hand = MeldValidator.sortHandGrouped(seat.hand, rules))
            else seat
        }
        _sortMode.value = SortMode.GROUP
        _gameState.value = state.copy(seats = updatedSeats)
        CardSoundEffects.play(CardSound.GROUP_RIFFLE)
        val best = MeldValidator.findCandidateMelds(updatedSeats.first { it.seatIndex == 0 }.hand, rules).firstOrNull()
        _selectedCardIds.value = best?.map { it.id }?.toSet() ?: emptySet()
        _toastMessage.value = if (best != null) "Best meld highlighted — tap DROP!" else "Hand grouped by potential melds."
    }

    fun cycleSortMode() {
        val state = _gameState.value ?: return
        val next = when (_sortMode.value) {
            SortMode.SUIT -> SortMode.RANK
            SortMode.RANK -> SortMode.GROUP
            SortMode.GROUP -> SortMode.SUIT
        }
        _sortMode.value = next
        val updatedSeats = state.seats.map { seat ->
            if (seat.seatIndex == 0) {
                val sorted = when (next) {
                    SortMode.SUIT -> MeldValidator.sortHandBySuit(seat.hand)
                    SortMode.RANK -> MeldValidator.sortHandByRank(seat.hand)
                    SortMode.GROUP -> MeldValidator.sortHandGrouped(seat.hand, rules)
                }
                seat.copy(hand = sorted)
            } else seat
        }
        _gameState.value = state.copy(seats = updatedSeats)
        CardSoundEffects.play(CardSound.GROUP_RIFFLE)
        _toastMessage.value = "Sorted by ${next.name.lowercase().replaceFirstChar { it.uppercase() }}"
    }

    fun leaveOrForfeitGame() {
        cancelLoops()
        lanAdapter.stop()
        _gameState.value = null
        _selectedCardIds.value = emptySet()
        _fxEvent.value = null
    }

    fun dispatchIntent(intent: GameIntent) {
        val current = _gameState.value ?: return
        when (val result = engine.applyIntent(current, intent)) {
            is ActionResult.Valid -> {
                _selectedCardIds.value = emptySet()
                _gameState.value = result.newState
                // Trigger matching audio + shining/fire particle FX
                if (result.newState.phase == GamePhase.ROUND_OVER) {
                    val reason = result.newState.settlement?.winReason
                    when (reason) {
                        WinReason.TONGITS -> {
                            CardSoundEffects.play(CardSound.WIN_FANFARE)
                            triggerFx(CardFxKind.TONGITS_FIRE)
                        }
                        WinReason.FIGHT -> {
                            CardSoundEffects.play(CardSound.FIGHT_HIT)
                            triggerFx(CardFxKind.FIGHT_FIRE)
                        }
                        else -> {
                            CardSoundEffects.play(CardSound.WIN_FANFARE)
                            triggerFx(CardFxKind.DROP_MELD)
                        }
                    }
                    cancelLoops()
                    persistMatchResult(result.newState)
                } else {
                    when (intent) {
                        is GameIntent.DrawFromStock, is GameIntent.DrawFromDiscard -> {
                            CardSoundEffects.play(CardSound.DRAW)
                            triggerFx(CardFxKind.DRAW)
                        }
                        is GameIntent.DiscardCard -> {
                            CardSoundEffects.play(CardSound.DISCARD)
                            triggerFx(CardFxKind.DISCARD)
                        }
                        is GameIntent.DropMeld -> {
                            CardSoundEffects.play(CardSound.DROP_MELD)
                            triggerFx(CardFxKind.DROP_MELD)
                        }
                        is GameIntent.SapawCard -> {
                            CardSoundEffects.play(CardSound.SAPAW_FIRE)
                            triggerFx(CardFxKind.SAPAW_FIRE)
                        }
                        is GameIntent.DeclareFight -> {
                            CardSoundEffects.play(CardSound.FIGHT_HIT)
                            triggerFx(CardFxKind.FIGHT_FIRE)
                        }
                        is GameIntent.DeclareTongits -> {
                            CardSoundEffects.play(CardSound.WIN_FANFARE)
                            triggerFx(CardFxKind.TONGITS_FIRE)
                        }
                        is GameIntent.ForfeitSeat -> Unit
                    }
                    startTurnTimer()
                    maybeRunBotTurn()
                }
            }
            is ActionResult.Rejected -> {
                CardSoundEffects.play(CardSound.ERROR_BUZZ)
                _toastMessage.value = result.reason
            }
        }
    }

    private fun persistMatchResult(state: GameState) {
        if (recordedRoundId == state.gameId) return
        recordedRoundId = state.gameId
        val settlement = state.settlement ?: return
        val humanDelta = settlement.coinDeltas[0] ?: 0L
        val didWin = settlement.winnerSeatIndex == 0
        val wasTongits = didWin && settlement.winReason == WinReason.TONGITS
        val currentCoins = currentProfileOrFallback().coins

        viewModelScope.launch {
            repository.recordMatchResult(
                userId = currentUserId,
                coinDelta = humanDelta,
                didWin = didWin,
                wasTongits = wasTongits,
                currentCoins = currentCoins,
            )
        }
    }

    private fun maybeRunBotTurn() {
        botTurnJob?.cancel()
        val state = _gameState.value ?: return
        if (state.phase != GamePhase.PLAYING) return
        val seat = state.activeSeat ?: return
        if (seat.isHuman) return

        botTurnJob = viewModelScope.launch {
            delay(ai.pickTurnDelayMs())
            val latest = _gameState.value ?: return@launch
            if (latest.phase != GamePhase.PLAYING || latest.activeSeatIndex != seat.seatIndex) return@launch
            val intent = ai.chooseNextIntent(
                state = latest,
                seatIndex = seat.seatIndex,
                difficulty = seat.difficulty ?: AiDifficulty.MEDIUM,
            ) ?: return@launch
            dispatchIntent(intent)
        }
    }

    private fun startTurnTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _gameState.value ?: break
                if (state.phase != GamePhase.PLAYING) break
                val next = (state.turnSecondsRemaining - 1).coerceAtLeast(0)
                _gameState.value = state.copy(turnSecondsRemaining = next)
                if (next == 0) {
                    val active = state.activeSeat ?: break
                    val autoIntent = ai.chooseNextIntent(state, active.seatIndex, AiDifficulty.EASY)
                    if (autoIntent != null) dispatchIntent(autoIntent)
                    break
                }
            }
        }
    }

    private fun cancelLoops() {
        botTurnJob?.cancel()
        timerJob?.cancel()
    }

    // Online rooms
    fun createOnlineRoom(table: TableConfig, buyIn: Long, maxPlayers: Int, onCreated: (GameRoom) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createOnlineRoom(
                userId = currentUserId,
                hostName = currentProfileOrFallback().displayName,
                table = table,
                buyIn = buyIn,
                maxPlayers = maxPlayers,
            )
            _isBusy.value = false
            res.onSuccess { room ->
                _activeOnlineRoom.value = room
                onCreated(room)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to create room."
            }
        }
    }

    fun joinOnlineRoom(roomCode: String, buyIn: Long, onJoined: (GameRoom) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.joinOnlineRoom(currentUserId, roomCode, buyIn)
            _isBusy.value = false
            res.onSuccess { room ->
                _activeOnlineRoom.value = room
                onJoined(room)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Could not join room."
            }
        }
    }

    // LAN Hotspot
    fun hostLanTable(onReady: (LanHostStatus) -> Unit = {}) {
        viewModelScope.launch {
            val code = TongitsRepository.generateRoomCode()
            val res = lanAdapter.startHost(code)
            res.onSuccess { onReady(it) }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Could not start LAN host." }
        }
    }

    fun joinLanTable(hostIp: String, roomCode: String, onReady: () -> Unit = {}) {
        viewModelScope.launch {
            val res = lanAdapter.joinHost(hostIp, roomCode)
            res.onSuccess { onReady() }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Could not connect to LAN host." }
        }
    }

    fun logFriendInvite(label: String) {
        val profile = currentProfileOrFallback()
        viewModelScope.launch {
            val res = repository.logReferralInvite(
                userId = currentUserId,
                inviteeLabel = label,
                referralCode = profile.referralCode,
                rewardCoins = rules.economy.referralRewardCoins,
            )
            res.onSuccess {
                _toastMessage.value = "Invite tracked! Reward unlocks once they complete their profile."
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Could not log invite."
            }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            cancelLoops()
            lanAdapter.stop()
            val res = repository.deleteAccountData(currentUserId)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Account deleted."
                onDeleted()
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Sign in again recently before deleting account."
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelLoops()
        lanAdapter.stop()
    }

    private companion object {
        const val TAG = "MainViewModel"
    }
}
