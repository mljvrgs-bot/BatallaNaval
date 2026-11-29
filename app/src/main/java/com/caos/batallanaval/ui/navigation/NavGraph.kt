package com.caos.batallanaval.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.caos.batallanaval.data.local.database.AppDatabase
import com.caos.batallanaval.data.repository.GameRepositoryImpl
import com.caos.batallanaval.domain.model.*
import com.caos.batallanaval.ui.screens.*
import com.caos.batallanaval.viewmodel.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

private class LocalGameHostViewModel(val session: GameSession) : ViewModel()
private fun <T : ViewModel> factory(build: () -> T): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <V : ViewModel> create(modelClass: Class<V>): V = build() as V
}

@Composable
fun NavGraph(navController: NavHostController) {
    NavHost(navController = navController, startDestination = Routes.LOGIN) {
        accountGraph(navController)
        composable(Routes.HOME) {
            HomeScreen(onStart = { navController.navigate(Routes.GAME_MODE) }, onHowToPlay = { navController.navigate(Routes.HOW_TO_PLAY) }, onProfile = { navController.navigate(Routes.PROFILE) }, onLeaderboard = { navController.navigate(Routes.LEADERBOARD) }, onSettings = { navController.navigate(Routes.SETTINGS) }, onNotifications = { navController.navigate(Routes.NOTIFICATIONS) })
        }
        composable(Routes.HOW_TO_PLAY) { HowToPlayScreen { navController.popBackStack() } }
        composable(Routes.GAME_MODE) {
            GameModeScreen(onSelectLocal = { navController.navigate(Routes.SHIP_PLACEMENT) }, onSelectOnline = { navController.navigate(Routes.INVITE_CODE) })
        }
        composable(Routes.INVITE_CODE) {
            var notice by remember { mutableStateOf(false) }
            InviteCodeScreen(onConnected = { notice = true })
            if (notice) AlertDialog(onDismissRequest = { notice = false }, title = { Text("Modo online") }, text = { Text("Pendiente de integración con Firebase.") }, confirmButton = { TextButton(onClick = { notice = false }) { Text("Aceptar") } })
        }
        composable(Routes.SHIP_PLACEMENT) {
            val context = LocalContext.current.applicationContext
            val host: LocalGameHostViewModel = viewModel(factory = factory { LocalGameHostViewModel(GameSession(GameRepositoryImpl(AppDatabase.getInstance(context).gameStateDao()))) })
            LocalGameFlow(host.session, onExit = { navController.popBackStack(Routes.GAME_MODE, false) }, onHome = { navController.popBackStack(Routes.HOME, false) })
        }
    }
}

@Composable
private fun LocalGameFlow(session: GameSession, onExit: () -> Unit, onHome: () -> Unit) {
    val state by session.state.collectAsStateWithLifecycle()
    val placement: ShipPlacementViewModel = viewModel(factory = factory { ShipPlacementViewModel(session) })
    val battle: BattleViewModel = viewModel(factory = factory { BattleViewModel(session) })
    val recovery: NewLifeViewModel = viewModel(factory = factory { NewLifeViewModel(session) })
    val result: ResultViewModel = viewModel(factory = factory { ResultViewModel(session) })
    val s = state
    if (s == null) {
        LocalGameMenu(session, onExit)
        return
    }
    when (s.phase) {
        GamePhase.PLACEMENT -> ShipPlacementScreen(placement, onExit)
        GamePhase.BATTLE -> BattleScreen(battle, onExit)
        GamePhase.NEW_LIFE -> {
            val pending = s.pendingRecovery
            if (pending != null && pending.isActivated && pending.opponentId == session.playerId && !pending.opponentPlacementConfirmed)
                ShipPlacementScreen(placement, onExit)
            else NewLifeScreen(recovery, onExit, onResumeCpu = { battle.resumeCpu() })
        }
        GamePhase.FINISHED -> ResultScreen(result, onPlayAgain = onExit, onHome = onHome)
        GamePhase.WAITING -> Text("Esperando jugador")
    }
}

@Composable
private fun LocalGameMenu(session: GameSession, onExit: () -> Unit) {
    val busy by session.busy.collectAsStateWithLifecycle()
    val storageError by session.storageError.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("Jugador") }
    var saves by remember { mutableStateOf<List<GameState>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(session) {
        try { saves = session.savedGames() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { message = "No se pudieron consultar las partidas." }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Partida local", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre del jugador") }, singleLine = true, enabled = !busy)
        Button(onClick = { scope.launch { if (!session.startLocal(name.trim())) message = "No se pudo crear la partida." } }, enabled = !busy && name.isNotBlank()) { Text("Nueva partida") }
        Text("Continuar partida")
        if (saves.isEmpty()) Text("No hay partidas guardadas.")
        saves.forEach { saved -> OutlinedButton(onClick = { scope.launch { if (!session.restore(saved.gameId)) message = "No se pudo recuperar la partida." } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("${saved.players.values.firstOrNull { !it.isCpu }?.name ?: "Jugador"} · ${saved.phase.name} · ${saved.gameId.take(8)}") } }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (storageError) Text("Error de almacenamiento", color = MaterialTheme.colorScheme.error)
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = onExit, enabled = !busy) { Text("Volver") }
    }
}
