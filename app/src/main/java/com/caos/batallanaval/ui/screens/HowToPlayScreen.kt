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
fun HowToPlayScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Manual de batalla", style = MaterialTheme.typography.headlineSmall)
        Text("Coloca cinco barcos en un tablero de 10 × 10, sin superponerlos. Orientación horizontal o vertical.")
        ShipType.entries.forEach { Text("${it.displayName}: ${it.size} casillas") }
        Text("Fichas de ataque", style = MaterialTheme.typography.titleLarge)
        Text("Estándar: una casilla. Doble: dos casillas horizontales. Cruzado: centro y vecinos ortogonales. Las fichas se reponen al agotarse.")
        Text("No repitas disparos. Reparación conserva los impactos registrados. Nueva Vida reinicia el tablero rival.")
        Text("Mecánicas especiales", style = MaterialTheme.typography.titleLarge)
        Text("Se sortean tres por partida. Cada jugador puede usar cada una una vez.")
        SpecialMechanicType.entries.forEach {
            val description = if (it == SpecialMechanicType.REPAIR) "Desplaza un barco dañado una casilla para reparar un impacto en un extremo, si el destino está libre y sin ataques." else it.description
            Text("${it.displayName}: $description")
        }
        Text("Nueva Vida permite recuperar el último barco destruido y obliga al rival a reubicar su flota.")
        Text("Comodines", style = MaterialTheme.typography.titleLarge)
        Joker.getAll().forEach { Text("${it.name}: ${it.description}") }
        Button(onClick = onBack) { Text("Volver") }
    }
}
