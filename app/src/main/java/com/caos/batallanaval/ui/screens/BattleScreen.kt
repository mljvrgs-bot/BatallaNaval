package com.caos.batallanaval.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caos.batallanaval.ui.components.BoardView
import com.caos.batallanaval.ui.components.PlayerInfoBar
import com.caos.batallanaval.ui.components.TurnIndicator
import com.caos.batallanaval.viewmodel.BattleViewModel
import com.caos.batallanaval.viewmodel.PowerUpType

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

    val selectedPowerUp by viewModel.selectedPowerUp.collectAsState()
    val radarUses by viewModel.radarUses.collectAsState()
    val airstrikeUses by viewModel.airstrikeUses.collectAsState()
    val repairUses by viewModel.repairUses.collectAsState()
    val hasNewLifeAvailable by viewModel.hasNewLifeAvailable.collectAsState()
    val isNewLifeReady by viewModel.isNewLifeReadyToActivate.collectAsState()
    val tacticalAlert by viewModel.tacticalAlert.collectAsState()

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
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        PlayerInfoBar(
            playerName = "Jugador 1",
            opponentName = if (isOnlineMode) "Rival Online" else "CPU"
        )
        TurnIndicator(isPlayerTurn = isPlayerTurn && !isNewLifeReady)

        // Barra de 4 poderes tácticos con colores llamativos y New Life bloqueado hasta morir el último barco
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PowerUpChip(
                title = "Radar ($radarUses)",
                activeColor = Color(0xFF0284C7), // Azul cian brillante
                isSelected = selectedPowerUp == PowerUpType.RADAR,
                enabled = isPlayerTurn && !isNewLifeReady && radarUses > 0,
                onClick = { viewModel.selectPowerUp(PowerUpType.RADAR) },
                modifier = Modifier.weight(1f)
            )
            PowerUpChip(
                title = "Cruz ($airstrikeUses)",
                activeColor = Color(0xFFEA580C), // Naranja fuego llamativo
                isSelected = selectedPowerUp == PowerUpType.AIRSTRIKE,
                enabled = isPlayerTurn && !isNewLifeReady && airstrikeUses > 0,
                onClick = { viewModel.selectPowerUp(PowerUpType.AIRSTRIKE) },
                modifier = Modifier.weight(1f)
            )
            PowerUpChip(
                title = "Reparar ($repairUses)",
                activeColor = Color(0xFF059669), // Verde esmeralda brillante
                isSelected = selectedPowerUp == PowerUpType.REPAIR,
                enabled = isPlayerTurn && !isNewLifeReady && repairUses > 0,
                onClick = { viewModel.selectPowerUp(PowerUpType.REPAIR) },
                modifier = Modifier.weight(1f)
            )
            PowerUpChip(
                title = if (isNewLifeReady) "¡NEW LIFE!" else if (hasNewLifeAvailable) "NewLife 🔒" else "Usado",
                activeColor = Color(0xFFD946EF), // Magenta neón al desbloquearse
                isSelected = isNewLifeReady,
                enabled = isNewLifeReady && hasNewLifeAvailable,
                onClick = { viewModel.selectPowerUp(PowerUpType.NEW_LIFE) },
                modifier = Modifier.weight(1.1f)
            )
        }

        // Banner de estado táctico
        tacticalAlert?.let { alert ->
            Surface(
                color = if (isNewLifeReady) Color(0xFF4A044E) else Color(0xFF0F172A),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (isNewLifeReady) Color(0xFFE879F9) else Color(0xFF38BDF8)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Text(
                    text = alert,
                    color = if (isNewLifeReady) Color.White else Color(0xFFF59E0B),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }

        // Contenedor con scroll para que ambos tableros se vean completos en cualquier pantalla
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isPlayerTurn && !isNewLifeReady) "TABLERO DE ATAQUE (TOCA PARA DISPARAR)" else "ESPERANDO ACCIÓN...",
                color = if (isPlayerTurn && !isNewLifeReady) Color(0xFFEF4444) else Color(0xFFF59E0B),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Box(modifier = Modifier.fillMaxWidth(0.86f)) {
                BoardView(
                    board = opponentBoard,
                    hideShips = true,
                    onCellClick = {
                        if (isPlayerTurn && !isNewLifeReady) {
                            viewModel.attackOpponent(it)
                        }
                    }
                )
            }

            Text(
                text = "TU TABLERO",
                color = Color(0xFF38BDF8),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Box(modifier = Modifier.fillMaxWidth(0.86f)) {
                BoardView(
                    board = playerBoard,
                    hideShips = false,
                    onCellClick = { }
                )
            }

            OutlinedButton(
                onClick = { viewModel.surrenderMatch() },
                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp)
            ) {
                Text("ABANDONAR PARTIDA", color = Color(0xFFEF4444), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PowerUpChip(
    title: String,
    activeColor: Color,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        border = if (enabled) BorderStroke(1.5.dp, if (isSelected) Color(0xFFFDE047) else Color.White.copy(alpha = 0.35f)) else null,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) Color(0xFFF59E0B) else activeColor,
            disabledContainerColor = Color(0xFF1E293B)
        ),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        modifier = modifier.height(40.dp)
    ) {
        Text(
            text = title,
            color = when {
                !enabled -> Color(0xFF64748B)
                isSelected -> Color(0xFF090D16)
                else -> Color.White
            },
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}