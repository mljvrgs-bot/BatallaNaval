package com.caos.batallanaval.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.caos.batallanaval.domain.model.Board
import com.caos.batallanaval.domain.model.Orientation
import com.caos.batallanaval.ui.components.BoardView
import com.caos.batallanaval.ui.components.ShipSelector
import com.caos.batallanaval.viewmodel.ShipPlacementViewModel

@Composable
fun ShipPlacementScreen(
    viewModel: ShipPlacementViewModel = viewModel(),
    onPlacementComplete: (playerBoard: Board, cpuBoard: Board) -> Unit
) {
    val board by viewModel.board.collectAsState()
    val selectedShipType by viewModel.selectedShipType.collectAsState()
    val currentOrientation by viewModel.currentOrientation.collectAsState()
    val placedShips by viewModel.placedShips.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090D16))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "DESPLIEGUE DE FLOTA",
            color = Color(0xFF38BDF8),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        ShipSelector(
            selectedType = selectedShipType,
            placedTypes = placedShips.keys,
            currentOrientation = currentOrientation,
            onSelectType = { viewModel.selectShipType(it) },
            onToggleOrientation = {
                val next = if (currentOrientation == Orientation.HORIZONTAL) {
                    Orientation.VERTICAL
                } else {
                    Orientation.HORIZONTAL
                }
                viewModel.setOrientation(next)
            }
        )

        BoardView(
            board = board,
            hideShips = false,
            onCellClick = { coord ->
                viewModel.placeShip(coord)
            }
        )

        Button(
            onClick = {
                onPlacementComplete(viewModel.board.value, viewModel.generateCpuBoard())
            },
            enabled = placedShips.size == 5,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(
                text = "CONFIRMAR Y COMBATIR (${placedShips.size}/5)",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}