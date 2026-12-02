package com.caos.batallanaval.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.caos.batallanaval.ui.screens.*
import com.caos.batallanaval.viewmodel.AuthViewModel
import com.caos.batallanaval.viewmodel.BattleViewModel
import com.caos.batallanaval.viewmodel.LobbyViewModel
import com.google.firebase.auth.FirebaseAuth

@Composable
fun NavGraph(navController: NavHostController) {
    val authViewModel: AuthViewModel = viewModel()
    val battleViewModel: BattleViewModel = viewModel()
    val lobbyViewModel: LobbyViewModel = viewModel()
    val authState by authViewModel.uiState.collectAsState()
    val activeRoom by lobbyViewModel.activeRoom.collectAsState()

    val startDestination = if (authState.isAuthenticated) Routes.HOME else Routes.LOGIN

    NavHost(navController = navController, startDestination = startDestination) {
        // --- Autenticación ---
        composable(Routes.LOGIN) {
            LoginScreen(
                viewModel = authViewModel,
                onNavigateToRegister = { navController.navigate(Routes.REGISTER) },
                onAuthSuccess = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.REGISTER) {
            RegisterScreen(
                viewModel = authViewModel,
                onNavigateToLogin = { navController.popBackStack() },
                onAuthSuccess = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        // --- Menú Principal ---
        composable(Routes.HOME) {
            HomeScreen(
                onStartGame = {
                    lobbyViewModel.resetLobbyState()
                    navController.navigate(Routes.GAME_MODE)
                },
                onHowToPlay = { navController.navigate(Routes.HOW_TO_PLAY) },
                onNavigateToProfile = { navController.navigate(Routes.PROFILE) },
                onNavigateToLeaderboard = { navController.navigate(Routes.LEADERBOARD) },
                onNavigateToSettings = { navController.navigate(Routes.SETTINGS) },
                onNavigateToNotifications = { navController.navigate(Routes.NOTIFICATIONS) }
            )
        }

        // --- Flujo de Juego ---
        composable(Routes.HOW_TO_PLAY) {
            HowToPlayScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.GAME_MODE) {
            GameModeScreen(
                onSelectLocal = {
                    lobbyViewModel.resetLobbyState()
                    navController.navigate(Routes.SHIP_PLACEMENT)
                },
                onSelectOnline = {
                    lobbyViewModel.resetLobbyState()
                    navController.navigate(Routes.INVITE_CODE)
                }
            )
        }
        composable(Routes.INVITE_CODE) {
            InviteCodeScreen(
                viewModel = lobbyViewModel,
                onConnected = { navController.navigate(Routes.SHIP_PLACEMENT) }
            )
        }
        composable(Routes.SHIP_PLACEMENT) {
            ShipPlacementScreen(
                onPlacementComplete = { playerBoard, cpuBoard ->
                    val room = activeRoom
                    val currentUid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                    if (room != null && room.roomCode.isNotBlank()) {
                        val isHost = room.hostId == currentUid
                        val opponentId = if (isHost) room.guestId else room.hostId
                        battleViewModel.initOnlineMatch(
                            roomCode = room.roomCode,
                            playerBoard = playerBoard,
                            isHost = isHost,
                            opponentId = opponentId,
                            sharedMechanics = room.selectedMechanics
                        )
                    } else {
                        battleViewModel.initMatch(playerBoard, cpuBoard)
                    }
                    navController.navigate(Routes.BATTLE)
                }
            )
        }
        composable(Routes.BATTLE) {
            BattleScreen(
                viewModel = battleViewModel,
                onTriggerNewLife = { navController.navigate(Routes.NEW_LIFE) },
                onGameOver = { navController.navigate(Routes.RESULT) }
            )
        }
        composable(Routes.NEW_LIFE) {
            val lastSunk by battleViewModel.lastSunkShip.collectAsState()
            NewLifeScreen(
                recoveredShipName = lastSunk?.type?.displayName ?: "Navío Enemigo",
                onAcceptMechanic = { navController.navigate(Routes.SHIP_PLACEMENT) },
                onDecline = { navController.navigate(Routes.RESULT) }
            )
        }
        composable(Routes.RESULT) {
            ResultScreen(
                onPlayAgain = {
                    lobbyViewModel.resetLobbyState()
                    navController.navigate(Routes.GAME_MODE)
                },
                onHome = {
                    lobbyViewModel.resetLobbyState()
                    navController.navigate(Routes.HOME)
                }
            )
        }

        // --- Comunidad, Estadísticas y Ajustes ---
        composable(Routes.PROFILE) {
            ProfileScreen(
                onBack = { navController.popBackStack() },
                onNavigateToSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(Routes.LEADERBOARD) {
            LeaderboardScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.NOTIFICATIONS) {
            NotificationsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                authViewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onLogoutSuccess = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
    }
}