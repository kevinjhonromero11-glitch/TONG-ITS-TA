package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.data.TongitsRepository
import com.example.game.model.AiDifficulty
import com.example.game.model.ConnectionStatus
import com.example.game.model.GameMode
import com.example.game.rules.RulesConfig
import com.example.ui.components.BeachFeltBackground
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.HomeLobbyScreen
import com.example.ui.screens.LanHotspotLobbyScreen
import com.example.ui.screens.OnlineRoomLobbyScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.ReferralsScreen
import com.example.ui.theme.ActionGold
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object Routes {
    const val HOME = "home"
    const val SETUP = "setup"
    const val TABLE = "table"
    const val ONLINE = "online"
    const val LAN = "lan"
    const val REFERRALS = "referrals"
    const val PROFILE = "profile"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(darkTheme = true) {
                TongitsAppRoot()
            }
        }
    }
}

@Composable
private fun TongitsAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            val credentialManager = CredentialManager.create(context)
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedTongitsApp(
                currentUserId = user.uid,
                fallbackDisplayName = user.displayName ?: user.email?.substringBefore("@") ?: "Player",
                onSignedOut = { currentUser = null },
            )
        }
    }
}

@Composable
private fun AuthenticatedTongitsApp(
    currentUserId: String,
    fallbackDisplayName: String,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val rules = RulesConfig.fromAssets(app)
                MainViewModel(
                    repository = TongitsRepository(db),
                    currentUserId = currentUserId,
                    rules = rules,
                    initialFallbackName = fallbackDisplayName,
                )
            }
        },
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val referralsState by viewModel.referralsState.collectAsStateWithLifecycle()
    val roomsState by viewModel.roomsState.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val selectedCards by viewModel.selectedCardIds.collectAsStateWithLifecycle()
    val reducedMotion by viewModel.reducedMotion.collectAsStateWithLifecycle()
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val fxEvent by viewModel.fxEvent.collectAsStateWithLifecycle()
    val lanStatus by viewModel.lanStatus.collectAsStateWithLifecycle()
    val activeRoom by viewModel.activeOnlineRoom.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    val profile = (profileState as? UiState.Success)?.data ?: viewModel.currentProfileOrFallback()
    val referrals = (referralsState as? UiState.Success)?.data ?: emptyList()
    val rooms = (roomsState as? UiState.Success)?.data ?: emptyList()
    val navController = rememberNavController()

    Box(modifier = Modifier.fillMaxSize()) {
        if (profileState is UiState.Loading) {
            BeachFeltBackground {
                CircularProgressIndicator(
                    color = ActionGold,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        } else {
            val startDest = if (profile.profileCompleted) Routes.HOME else Routes.SETUP
            NavHost(navController = navController, startDestination = startDest) {
                composable(Routes.SETUP) {
                    ProfileSetupScreen(
                        initialName = profile.displayName.ifBlank { fallbackDisplayName },
                        initialAvatarKey = profile.avatarKey,
                        rules = viewModel.rules,
                        isBusy = isBusy,
                        onSave = { name, avatarKey, avatarUri, referredBy ->
                            viewModel.saveProfile(name, avatarKey, avatarUri, referredBy) {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.SETUP) { inclusive = true }
                                }
                            }
                        },
                    )
                }

                composable(Routes.HOME) {
                    HomeLobbyScreen(
                        profile = profile,
                        rules = viewModel.rules,
                        rooms = rooms,
                        onStartPractice = { table, buyIn, botCount, diff ->
                            viewModel.startPracticeGame(table, buyIn, botCount, diff)
                            navController.navigate(Routes.TABLE)
                        },
                        onOpenOnlineLobby = { navController.navigate(Routes.ONLINE) },
                        onOpenLanLobby = { navController.navigate(Routes.LAN) },
                        onOpenReferrals = { navController.navigate(Routes.REFERRALS) },
                        onOpenProfile = { navController.navigate(Routes.PROFILE) },
                    )
                }

                composable(Routes.TABLE) {
                    val activeGame = gameState
                    if (activeGame != null) {
                        GameTableScreen(
                            state = activeGame,
                            engine = viewModel.engine,
                            selectedCardIds = selectedCards,
                            reducedMotion = reducedMotion,
                            soundEnabled = soundEnabled,
                            fxEvent = fxEvent,
                            onToggleReducedMotion = viewModel::setReducedMotion,
                            onToggleSoundEnabled = viewModel::setSoundEnabled,
                            onHandCardClick = viewModel::onHandCardTapped,
                            onDrawStock = viewModel::drawFromStock,
                            onDrawDiscard = viewModel::drawFromDiscard,
                            onDrop = viewModel::dropSelectedMeld,
                            onFight = viewModel::declareFight,
                            onSapaw = viewModel::trySapawSelectedOrAuto,
                            onSapawOntoMeld = viewModel::sapawOntoMeld,
                            onGroup = viewModel::groupHand,
                            onSortCycle = viewModel::cycleSortMode,
                            onDealAfterFirstThree = viewModel::startRoundAfterFirstThree,
                            onReRollFirstThree = viewModel::reRollFirstThree,
                            onPlayAgain = viewModel::playAgainSameTable,
                            onLeaveTable = {
                                viewModel.leaveOrForfeitGame()
                                navController.popBackStack(Routes.HOME, inclusive = false)
                            },
                        )
                    } else {
                        LaunchedEffect(Unit) {
                            navController.popBackStack(Routes.HOME, inclusive = false)
                        }
                    }
                }

                composable(Routes.ONLINE) {
                    OnlineRoomLobbyScreen(
                        rules = viewModel.rules,
                        activeRoom = activeRoom,
                        userCoins = profile.coins,
                        isBusy = isBusy,
                        onCreateRoom = { table, buyIn, maxP ->
                            viewModel.createOnlineRoom(table, buyIn, maxP) {}
                        },
                        onJoinRoom = { code, buyIn ->
                            viewModel.joinOnlineRoom(code, buyIn) {}
                        },
                        onStartMatchFromRoom = { table, buyIn, roomCode ->
                            viewModel.startPracticeGame(
                                tableConfig = table,
                                buyIn = buyIn,
                                botCount = 2,
                                difficulty = AiDifficulty.MEDIUM,
                                mode = GameMode.ONLINE_ROOM,
                                roomCode = roomCode,
                                connectionStatus = ConnectionStatus.CONNECTED,
                            )
                            navController.navigate(Routes.TABLE)
                        },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.LAN) {
                    LanHotspotLobbyScreen(
                        lanStatus = lanStatus,
                        rules = viewModel.rules,
                        userCoins = profile.coins,
                        onHostLan = { viewModel.hostLanTable() },
                        onJoinLan = { ip, code ->
                            viewModel.joinLanTable(ip, code) {
                                viewModel.showToast("Connected to LAN host!")
                            }
                        },
                        onStartLocalMatch = { table, buyIn, code ->
                            viewModel.startPracticeGame(
                                tableConfig = table,
                                buyIn = buyIn,
                                botCount = 2,
                                difficulty = AiDifficulty.MEDIUM,
                                mode = GameMode.LAN_HOTSPOT,
                                roomCode = code,
                                connectionStatus = ConnectionStatus.HOST_LAN,
                            )
                            navController.navigate(Routes.TABLE)
                        },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.REFERRALS) {
                    ReferralsScreen(
                        profile = profile,
                        referrals = referrals,
                        rules = viewModel.rules,
                        onLogInvite = viewModel::logFriendInvite,
                        onCopied = viewModel::showToast,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.PROFILE) {
                    ProfileSettingsScreen(
                        profile = profile,
                        reducedMotion = reducedMotion,
                        onToggleReducedMotion = viewModel::setReducedMotion,
                        onEditProfile = { navController.navigate(Routes.SETUP) },
                        onSignOut = {
                            signOutUser(credentialManager, scope, onSignOutComplete = onSignedOut)
                        },
                        onDeleteAccount = {
                            viewModel.deleteAccount { onSignedOut() }
                        },
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = 16.dp),
        )
    }
}
