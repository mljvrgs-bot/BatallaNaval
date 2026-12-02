package com.caos.batallanaval.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caos.batallanaval.ui.components.BoardView
import com.caos.batallanaval.ui.components.PlayerInfoBar
import com.caos.batallanaval.ui.components.TurnIndicator
import com.caos.batallanaval.viewmodel.BattleViewModel

@Composable
fun BattleScreen(
    viewModel: BattleViewModel,
    onTriggerNewLife: () -> Unit,
    onGameOver: () -> Unit
) {
    val playerBoard by viewModel.playerBoard.collectAsState()
    val opponentBoard by viewModel.opponentBoard.collectAsState()
    val isPlayerTurn by viewModel.isPlayerTurn.collectAsState()
    val triggerNewLife by viewModel.triggerNewLifeEvent.collectAsState()
    val isGameOver by viewModel.isGameOver.collectAsState()
    val isOnlineMode by viewModel.isOnlineMode.collectAsState()
    val isWaitingOpponent by viewModel.isWaitingOpponentBoard.collectAsState()
    val mechanics by viewModel.activeMechanics.collectAsState()

    LaunchedEffect(triggerNewLife) {
        if (triggerNewLife) {
            viewModel.consumeNewLifeEvent()
            onTriggerNewLife()
        }
    }

    LaunchedEffect(isGameOver) {
        if (isGameOver) {
            onGameOver()
        }
    }

    if (isWaitingOpponent) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF090D16)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(color = Color(0xFF38BDF8))
            Spacer(modifier = Modifier.height(16.dp))
            Text("Esperando a que el oponente confirme su flota...", color = Color.White, fontSize = 15.sp)
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090D16))
    ) {
        PlayerInfoBar(
            playerName = "Jugador 1",
            opponentName = if (isOnlineMode) "Rival Online" else "CPU"
        )
        TurnIndicator(isPlayerTurn = isPlayerTurn)

        if (mechanics.isNotEmpty()) {
            Text(
                text = "Mecánicas activas: ${mechanics.joinToString(" • ")}",
                color = Color(0xFFF59E0B),
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Text("TABLERO DE ATAQUE (RIVAL)", color = Color(0xFFEF4444), fontSize = 12.sp)
            BoardView(
                board = opponentBoard,
                hideShips = true,
                onCellClick = { viewModel.attackOpponent(it) }
            )

            Text("TU TABLERO", color = Color(0xFF38BDF8), fontSize = 12.sp)
            BoardView(
                board = playerBoard,
                hideShips = false,
                onCellClick = { }
            )
        }

        OutlinedButton(
            onClick = { viewModel.surrenderMatch() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text("ABANDONAR PARTIDA", color = Color(0xFFEF4444), fontSize = 12.sp)
        }
    }
}