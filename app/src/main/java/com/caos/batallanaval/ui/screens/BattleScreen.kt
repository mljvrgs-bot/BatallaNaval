package com.caos.batallanaval.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.caos.batallanaval.domain.model.*
import com.caos.batallanaval.ui.components.BoardView
import com.caos.batallanaval.viewmodel.*

@Composable
fun BattleScreen(vm: BattleViewModel, onExit: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val storageError by vm.storageError.collectAsStateWithLifecycle()
    val token by vm.selectedToken.collectAsStateWithLifecycle()
    val s = state ?: return
    val player = s.players.values.firstOrNull { !it.isCpu } ?: return
    val own = s.getBoard(player.id) ?: return
    val rawEnemy = s.getOpponentBoard(player.id) ?: return
    val revealed = s.revealedCoordinates[player.id].orEmpty()
    val enemy = rawEnemy.copy(ships = emptyList(), grid = rawEnemy.grid.mapValues { (coord, cell) ->
        if (cell.state == CellState.SHIP && coord !in revealed) Cell(coord) else cell.copy(shipId = null)
    })
    val canPlay = s.isTurnOf(player.id) && !busy
    var targeting by remember(s.gameId, s.phase) { mutableStateOf<SpecialMechanicType?>(null) }
    var confirmAbandon by remember { mutableStateOf(false) }
    LaunchedEffect(s.currentTurnPlayerId, s.revision, busy) {
        if (!busy && s.isTurnOf(player.id)) {
            if (!player.hasToken(token)) TurnToken.getAll().firstOrNull { player.hasToken(it.id) }?.let { vm.selectToken(it.id) }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Batalla naval", style = MaterialTheme.typography.headlineSmall)
        Text(if (s.isTurnOf(player.id)) "Tu turno" else "Turno de la CPU")
        Text("Flota propia: ${own.remainingShipsCount} | Rival: ${rawEnemy.remainingShipsCount}")
        Text("Fichas disponibles")
        TurnToken.getAll().forEach { t -> FilterChip(selected = token == t.id, onClick = { targeting = null; vm.selectToken(t.id) }, enabled = canPlay && player.hasToken(t.id), label = { Text("${t.name}: ${player.getTokenQuantity(t.id)}") }) }
        Text("Comodines: " + Joker.getAll().filter { player.hasJoker(it.id) }.joinToString { it.name }.ifEmpty { "Ninguno" })
        Text("Mecánicas especiales")
        s.selectedMechanics.forEach { type ->
            val used = player.hasUsedMechanic(type)
            OutlinedButton(enabled = canPlay && !used && type != SpecialMechanicType.NEW_LIFE, onClick = {
                if (type == SpecialMechanicType.RADAR || type == SpecialMechanicType.REPAIR) targeting = type
                else { targeting = null; vm.activateMechanic(type) }
            }) { Text(type.displayName + if (used) " (usada)" else "") }
        }
        if (targeting != null) {
            Text(if (targeting == SpecialMechanicType.RADAR) "Selecciona el centro del radar en el tablero enemigo" else "Selecciona un impacto en tu tablero")
            TextButton(onClick = { targeting = null }) { Text("Cancelar selección") }
        }
        Text("Tablero enemigo", style = MaterialTheme.typography.titleMedium)
        BoardView(enemy, enabled = canPlay && targeting != SpecialMechanicType.REPAIR, revealed = revealed, onCellClick = { coord ->
            if (targeting == SpecialMechanicType.RADAR) { vm.activateMechanic(SpecialMechanicType.RADAR, coord); targeting = null }
            else if (enemy.canAttack(coord) && player.hasToken(token)) vm.attackOpponent(coord)
        })
        Text("Tu tablero", style = MaterialTheme.typography.titleMedium)
        BoardView(own, enabled = canPlay && targeting == SpecialMechanicType.REPAIR, onCellClick = { coord ->
            val ship = own.getShipAt(coord)
            if (ship != null && ship.hasHit(coord) && !ship.isSunk) { vm.activateMechanic(SpecialMechanicType.REPAIR, coord, ship.id); targeting = null }
        })
        Text("Azul: barco · punto: agua · X: impacto · borde amarillo: radar")
        GameFeedback(error, storageError, busy)
        if (!busy && !s.isTurnOf(player.id)) OutlinedButton(onClick = { vm.resumeCpu() }) { Text("Reanudar CPU") }
        OutlinedButton(onClick = onExit, enabled = !busy) { Text("Salir y conservar partida") }
        TextButton(onClick = { confirmAbandon = true }, enabled = !busy) { Text("Abandonar partida") }
    }
    if (confirmAbandon) AlertDialog(onDismissRequest = { confirmAbandon = false }, title = { Text("¿Abandonar la partida?") }, text = { Text("Se registrará la derrota.") }, confirmButton = { TextButton(onClick = { confirmAbandon = false; vm.abandon() }) { Text("Abandonar") } }, dismissButton = { TextButton(onClick = { confirmAbandon = false }) { Text("Cancelar") } })
}
