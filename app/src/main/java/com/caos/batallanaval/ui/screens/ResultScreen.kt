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
fun ResultScreen(vm: ResultViewModel, onPlayAgain: () -> Unit, onHome: () -> Unit) {
    val result by vm.result.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val match = result
        if (match == null) Text("Cargando resultado…") else {
            Text(if (match.won) "¡Victoria!" else "Derrota", style = MaterialTheme.typography.headlineLarge)
            Text("Ganador: ${match.winnerName ?: "Sin ganador"}")
            Text("Barcos propios a flote: ${match.remainingShips}")
            Text("Barcos enemigos hundidos: ${match.enemyShipsSunk}")
        }
        Button(onClick = onPlayAgain) { Text("Jugar de nuevo") }
        OutlinedButton(onClick = onHome) { Text("Volver al inicio") }
    }
}
