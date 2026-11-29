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
fun ShipPlacementScreen(vm: ShipPlacementViewModel, onExit: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val selected by vm.selectedShipType.collectAsStateWithLifecycle()
    val orientation by vm.currentOrientation.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val storageError by vm.storageError.collectAsStateWithLifecycle()
    val player = state?.players?.values?.firstOrNull { !it.isCpu } ?: return
    val board = state?.getBoard(player.id) ?: return
    val ready = player.isReady
    LaunchedEffect(board.ships, selected) {
        if (selected == null || board.ships.any { it.type == selected })
            ShipType.entries.firstOrNull { type -> board.ships.none { it.type == type } }?.let(vm::selectShipType)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Posicionamiento", style = MaterialTheme.typography.headlineSmall)
        Text("Flota: ${board.ships.size}/5")
        ShipType.entries.forEach { type ->
            val ship = board.ships.firstOrNull { it.type == type }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                FilterChip(selected = selected == type, onClick = { vm.selectShipType(type) }, enabled = !busy && !ready && ship == null, label = { Text("${type.displayName} (${type.size})") })
                if (ship != null) TextButton(onClick = { vm.removeShip(ship.id) }, enabled = !busy && !ready) { Text("Quitar") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Orientation.entries.forEach { value -> FilterChip(selected = orientation == value, onClick = { vm.setOrientation(value) }, enabled = !busy && !ready, label = { Text(if (value == Orientation.HORIZONTAL) "Horizontal" else "Vertical") }) }
        }
        BoardView(board, enabled = !busy && !ready && selected != null, onCellClick = vm::placeShip)
        Text("Mecánicas: " + state?.selectedMechanics.orEmpty().joinToString { it.displayName })
        GameFeedback(error, storageError, busy)
        Button(onClick = { vm.confirmPlacement() }, enabled = !busy && !ready && board.isFleetComplete, modifier = Modifier.fillMaxWidth()) { Text("Confirmar flota") }
        OutlinedButton(onClick = onExit, enabled = !busy) { Text("Salir y conservar partida") }
    }
}

@Composable
internal fun GameFeedback(error: GameError?, storageError: Boolean, busy: Boolean) {
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (storageError) Text("No se pudo guardar o recuperar la partida. Reintenta.", color = MaterialTheme.colorScheme.error)
    error?.let { Text("Acción rechazada: ${it.name}", color = MaterialTheme.colorScheme.error) }
}
