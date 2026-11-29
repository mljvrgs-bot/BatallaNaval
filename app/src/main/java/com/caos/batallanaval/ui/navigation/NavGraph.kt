package com.caos.batallanaval.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.caos.batallanaval.ui.screens.*

@Composable
fun NavGraph(navController: NavHostController) {
    NavHost(navController = navController, startDestination = Routes.LOGIN) {

        // Rutas de cuenta y comunidad (definidas en AccountGraph.kt).
        accountGraph(navController)

        composable(Routes.HOME) {
            HomeScreen(
                onStart = { navController.navigate(Routes.GAME_MODE) },
                onHowToPlay = { navController.navigate(Routes.HOW_TO_PLAY) },
                onProfile = { navController.navigate(Routes.PROFILE) },
                onLeaderboard = { navController.navigate(Routes.LEADERBOARD) },
                onSettings = { navController.navigate(Routes.SETTINGS) },
                onNotifications = { navController.navigate(Routes.NOTIFICATIONS) }
            )
        }
        composable(Routes.HOW_TO_PLAY) {
            HowToPlayScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.GAME_MODE) {
            GameModeScreen(
                onSelectLocal = { navController.navigate(Routes.SHIP_PLACEMENT) },
                onSelectOnline = { navController.navigate(Routes.INVITE_CODE) }
            )
        }
        composable(Routes.INVITE_CODE) {
            InviteCodeScreen(onConnected = { navController.navigate(Routes.SHIP_PLACEMENT) })
        }
        composable(Routes.SHIP_PLACEMENT) {
            ShipPlacementScreen(onPlacementComplete = { navController.navigate(Routes.BATTLE) })
        }
        composable(Routes.BATTLE) {
            BattleScreen(
                onTriggerNewLife = { navController.navigate(Routes.NEW_LIFE) },
                onGameOver = { navController.navigate(Routes.RESULT) }
            )
        }
        composable(Routes.NEW_LIFE) {
            NewLifeScreen(
                recoveredShipName = "Ultimo Barco Destruido",
                onAcceptMechanic = { navController.navigate(Routes.SHIP_PLACEMENT) },
                onDecline = { navController.navigate(Routes.RESULT) }
            )
        }
        composable(Routes.RESULT) {
            ResultScreen(
                // popBackStack vuelve a una pantalla que ya esta en la pila,
                // asi no se acumulan partidas viejas en el historial.
                onPlayAgain = { navController.popBackStack(Routes.GAME_MODE, inclusive = false) },
                onHome = { navController.popBackStack(Routes.HOME, inclusive = false) }
            )
        }
    }
}