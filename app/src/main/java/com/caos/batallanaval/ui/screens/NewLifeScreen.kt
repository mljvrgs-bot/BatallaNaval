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
fun NewLifeScreen(vm: NewLifeViewModel, onExit: () -> Unit, onResumeCpu: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val storageError by vm.storageError.collectAsStateWithLifecycle()
    val orientation by vm.orientation.collectAsStateWithLifecycle()
    val s = state ?: return
    val pending = s.pendingRecovery ?: return
    val player = s.players.values.firstOrNull { !it.isCpu } ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Nueva Vida", style = MaterialTheme.typography.headlineSmall)
        if (pending.playerId == player.id) {
            Text("Barco recuperable: ${pending.ship.type.displayName} (${pending.ship.size} casillas)")
            if (!pending.isActivated) {
                Text("Recupera tu último barco. El rival deberá reubicar su flota.")
                Button(onClick = { vm.accept() }, enabled = !busy) { Text("Activar Nueva Vida") }
                OutlinedButton(onClick = { vm.decline() }, enabled = !busy) { Text("Aceptar derrota") }
            } else if (!pending.recoveredShipPlaced) {
                Orientation.entries.forEach { value -> FilterChip(selected = orientation == value, onClick = { vm.setOrientation(value) }, enabled = !busy, label = { Text(if (value == Orientation.HORIZONTAL) "Horizontal" else "Vertical") }) }
                s.getBoard(player.id)?.let { BoardView(it, enabled = !busy, onCellClick = { coord -> vm.recover(coord) }) }
            } else Text("Barco recuperado. Esperando al rival.")
        } else Text("El rival está recuperando su barco.")
        GameFeedback(error, storageError, busy)
        if (!busy && (pending.recoveredShipPlaced || pending.playerId != player.id)) OutlinedButton(onClick = onResumeCpu) { Text("Reanudar CPU") }
        OutlinedButton(onClick = onExit, enabled = !busy) { Text("Salir y conservar partida") }
    }
}
