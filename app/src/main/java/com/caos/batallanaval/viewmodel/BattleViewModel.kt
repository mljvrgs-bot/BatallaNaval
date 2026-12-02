package com.caos.batallanaval.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caos.batallanaval.data.remote.FirebaseGameSyncService
import com.caos.batallanaval.data.remote.FirebaseSocialService
import com.caos.batallanaval.data.remote.RemoteActionEvent
import com.caos.batallanaval.domain.engine.AttackResult
import com.caos.batallanaval.domain.engine.CpuOpponent
import com.caos.batallanaval.domain.engine.NavalEngine
import com.caos.batallanaval.domain.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class PowerUpType(val label: String) {
    RADAR("Radar"),
    AIRSTRIKE("Cruz 5x"),
    REPAIR("Reparar"),
    NEW_LIFE("New Life")
}

class BattleViewModel(
    private val engine: NavalEngine = NavalEngine(),
    private val cpuOpponent: CpuOpponent = CpuOpponent(),
    private val socialService: FirebaseSocialService = FirebaseSocialService(),
    private val syncService: FirebaseGameSyncService = FirebaseGameSyncService()
) : ViewModel() {

    private val _playerBoard = MutableStateFlow(Board())
    val playerBoard: StateFlow<Board> = _playerBoard

    private val _opponentBoard = MutableStateFlow(Board())
    val opponentBoard: StateFlow<Board> = _opponentBoard

    private val _isPlayerTurn = MutableStateFlow(true)
    val isPlayerTurn: StateFlow<Boolean> = _isPlayerTurn

    private val _lastSunkShip = MutableStateFlow<Ship?>(null)
    val lastSunkShip: StateFlow<Ship?> = _lastSunkShip

    private val _hasNewLifeAvailable = MutableStateFlow(true)
    val hasNewLifeAvailable: StateFlow<Boolean> = _hasNewLifeAvailable

    // Solo se pone en true cuando muere el último barco del jugador
    private val _isNewLifeReadyToActivate = MutableStateFlow(false)
    val isNewLifeReadyToActivate: StateFlow<Boolean> = _isNewLifeReadyToActivate

    private val _triggerNewLifeEvent = MutableStateFlow(false)
    val triggerNewLifeEvent: StateFlow<Boolean> = _triggerNewLifeEvent

    private val _isGameOver = MutableStateFlow(false)
    val isGameOver: StateFlow<Boolean> = _isGameOver

    private val _winner = MutableStateFlow<String?>(null)
    val winner: StateFlow<String?> = _winner

    private val _isOnlineMode = MutableStateFlow(false)
    val isOnlineMode: StateFlow<Boolean> = _isOnlineMode

    private val _isWaitingOpponentBoard = MutableStateFlow(false)
    val isWaitingOpponentBoard: StateFlow<Boolean> = _isWaitingOpponentBoard

    // Estado de comodines / poderes tácticos
    private val _selectedPowerUp = MutableStateFlow<PowerUpType?>(null)
    val selectedPowerUp: StateFlow<PowerUpType?> = _selectedPowerUp

    private val _radarUses = MutableStateFlow(1)
    val radarUses: StateFlow<Int> = _radarUses

    private val _airstrikeUses = MutableStateFlow(1)
    val airstrikeUses: StateFlow<Int> = _airstrikeUses

    private val _repairUses = MutableStateFlow(1)
    val repairUses: StateFlow<Int> = _repairUses

    private val _tacticalAlert = MutableStateFlow<String?>(null)
    val tacticalAlert: StateFlow<String?> = _tacticalAlert

    private var onlineRoomCode: String = ""
    private var opponentUid: String = ""
    private var isHostPlayer: Boolean = true
    private var actionRevision: Int = 0
    private var enemySunkShipsCount: Int = 0
    private var syncJob: Job? = null
    private var roomStatusJob: Job? = null
    private var cpuTurnJob: Job? = null

    fun initMatch(playerBoard: Board, cpuBoard: Board) {
        syncJob?.cancel()
        roomStatusJob?.cancel()
        cpuTurnJob?.cancel()
        _isOnlineMode.value = false
        _isWaitingOpponentBoard.value = false
        onlineRoomCode = ""
        _playerBoard.value = playerBoard
        _opponentBoard.value = cpuBoard
        _isPlayerTurn.value = true
        _lastSunkShip.value = null
        _hasNewLifeAvailable.value = true
        _isNewLifeReadyToActivate.value = false
        _triggerNewLifeEvent.value = false
        _isGameOver.value = false
        _winner.value = null
        resetPowerUps()
    }

    fun initOnlineMatch(
        roomCode: String,
        playerBoard: Board,
        isHost: Boolean,
        opponentId: String,
        sharedMechanics: List<String>
    ) {
        syncJob?.cancel()
        roomStatusJob?.cancel()
        cpuTurnJob?.cancel()
        _isOnlineMode.value = true
        _isWaitingOpponentBoard.value = true
        onlineRoomCode = roomCode
        isHostPlayer = isHost
        opponentUid = opponentId
        actionRevision = 0
        enemySunkShipsCount = 0

        _playerBoard.value = playerBoard
        _opponentBoard.value = Board()
        _isPlayerTurn.value = isHost
        _lastSunkShip.value = null
        _hasNewLifeAvailable.value = true
        _isNewLifeReadyToActivate.value = false
        _triggerNewLifeEvent.value = false
        _isGameOver.value = false
        _winner.value = null
        resetPowerUps()

        viewModelScope.launch {
            syncService.submitPrivateBoard(roomCode, playerBoard, isHost)
        }

        roomStatusJob = viewModelScope.launch {
            syncService.observeRoomStatus(roomCode).collect { room ->
                if (room == null) return@collect
                if (room.status == "BATTLE") {
                    _isWaitingOpponentBoard.value = false
                    _isPlayerTurn.value = (room.currentTurnPlayerId == syncService.currentUid)
                } else if (room.status == "FINISHED" && !_isGameOver.value) {
                    val iWon = room.winnerId == syncService.currentUid
                    _isGameOver.value = true
                    _winner.value = if (iWon) "Jugador 1 (Victoria)" else "Oponente"
                    val score = calculateMatchScore(won = iWon)
                    socialService.recordMatchResult(won = iWon, score = score)
                }
            }
        }

        syncJob = viewModelScope.launch {
            syncService.observeOpponentActions(roomCode).collect { event ->
                if (event.revision <= actionRevision) return@collect
                actionRevision = event.revision
                handleRemoteEvent(event)
            }
        }
    }

    private fun resetPowerUps() {
        _selectedPowerUp.value = null
        _radarUses.value = 1
        _airstrikeUses.value = 1
        _repairUses.value = 1
        _tacticalAlert.value = null
    }

    fun selectPowerUp(type: PowerUpType) {
        if (_isGameOver.value || _isWaitingOpponentBoard.value) return

        // El botón New Life solo funciona cuando murió tu último barco
        if (type == PowerUpType.NEW_LIFE) {
            if (_isNewLifeReadyToActivate.value && _hasNewLifeAvailable.value) {
                activateNewLifePower()
            }
            return
        }

        if (!_isPlayerTurn.value || _isNewLifeReadyToActivate.value) return

        if (_selectedPowerUp.value == type) {
            _selectedPowerUp.value = null
            _tacticalAlert.value = null
            return
        }

        when (type) {
            PowerUpType.RADAR -> {
                if (_radarUses.value <= 0) return
                _selectedPowerUp.value = PowerUpType.RADAR
                _tacticalAlert.value = "RADAR ACTIVO: Toca una casilla enemiga para escanear zona 3x3."
            }
            PowerUpType.AIRSTRIKE -> {
                if (_airstrikeUses.value <= 0) return
                _selectedPowerUp.value = PowerUpType.AIRSTRIKE
                _tacticalAlert.value = "CRUZ 5X ACTIVA: Toca el centro del bombardeo en el tablero rival."
            }
            PowerUpType.REPAIR -> {
                if (_repairUses.value <= 0) return
                executeRepairPowerUp()
            }
            else -> {}
        }
    }

    /**
     * Activa New Life cuando el jugador pulsa el botón desbloqueado tras perder su último barco:
     * Revive el último barco hundido y devuelve el turno al jugador.
     */
    fun activateNewLifePower() {
        if (!_isNewLifeReadyToActivate.value || !_hasNewLifeAvailable.value) return

        val currentBoard = _playerBoard.value
        val shipToRevive = _lastSunkShip.value ?: currentBoard.ships.lastOrNull() ?: return

        shipToRevive.hits.clear()
        val updatedGrid = currentBoard.grid.toMutableMap()
        shipToRevive.positions.forEach { coord ->
            updatedGrid[coord] = updatedGrid[coord]!!.copy(state = CellState.SHIP)
        }

        _playerBoard.value = currentBoard.copy(grid = updatedGrid)
        _hasNewLifeAvailable.value = false
        _isNewLifeReadyToActivate.value = false
        _isPlayerTurn.value = true
        _tacticalAlert.value = "¡NEW LIFE ACTIVADO! Tu ${shipToRevive.type.displayName} ha sido restaurado."
    }

    private fun executeRepairPowerUp() {
        val currentBoard = _playerBoard.value
        val damagedShip = currentBoard.ships.firstOrNull { !it.isSunk && it.hits.isNotEmpty() }

        if (damagedShip == null) {
            _tacticalAlert.value = "No tienes barcos dañados para reparar aún."
            _selectedPowerUp.value = null
            return
        }

        val repairedCoord = damagedShip.hits.first()
        damagedShip.hits.remove(repairedCoord)

        val updatedGrid = currentBoard.grid.toMutableMap()
        updatedGrid[repairedCoord] = updatedGrid[repairedCoord]!!.copy(state = CellState.SHIP)
        _playerBoard.value = currentBoard.copy(grid = updatedGrid)

        _repairUses.value -= 1
        _selectedPowerUp.value = null
        _tacticalAlert.value = "REPARACIÓN COMPLETADA: Casilla (${repairedCoord.row + 1}, ${repairedCoord.col + 1}) restaurada."
    }

    fun attackOpponent(coord: Coordinate) {
        if (!_isPlayerTurn.value || _isGameOver.value || _isWaitingOpponentBoard.value || _isNewLifeReadyToActivate.value) return

        val activePower = _selectedPowerUp.value
        if (activePower == PowerUpType.RADAR) {
            executeRadarScan(coord)
            return
        }

        if (activePower == PowerUpType.AIRSTRIKE) {
            executeAirstrike(coord)
            return
        }

        if (_isOnlineMode.value) {
            val cell = _opponentBoard.value.grid[coord] ?: return
            if (cell.state != CellState.EMPTY) return

            _isPlayerTurn.value = false
            _tacticalAlert.value = "Disparo enviado. Esperando respuesta del rival..."
            actionRevision++
            viewModelScope.launch {
                syncService.publishAction(
                    roomCode = onlineRoomCode,
                    event = RemoteActionEvent(
                        revision = actionRevision,
                        actionType = "ATTACK",
                        row = coord.row,
                        col = coord.col,
                        nextTurnPlayerId = opponentUid
                    )
                )
            }
            return
        }

        // Modo Local contra CPU
        val (updatedBoard, result) = engine.processAttack(_opponentBoard.value, coord)
        if (result is AttackResult.Invalid) return

        _opponentBoard.value = updatedBoard
        _tacticalAlert.value = when (result) {
            is AttackResult.Hit -> "¡IMPACTO EN NAVÍO ENEMIGO!"
            is AttackResult.Sunk -> "¡HUNDISTE EL ${result.ship.type.displayName.uppercase()}!"
            else -> "Agua..."
        }

        if (checkLocalEnemyDefeated()) return

        _isPlayerTurn.value = false
        scheduleCpuTurn()
    }

    private fun executeRadarScan(center: Coordinate) {
        _radarUses.value -= 1
        _selectedPowerUp.value = null

        if (_isOnlineMode.value) {
            _tacticalAlert.value = "PULSO DE RADAR ENVIADO en (${center.row + 1}, ${center.col + 1})."
            actionRevision++
            viewModelScope.launch {
                syncService.publishAction(
                    roomCode = onlineRoomCode,
                    event = RemoteActionEvent(
                        revision = actionRevision,
                        actionType = "MECHANIC",
                        mechanicName = "RADAR",
                        row = center.row,
                        col = center.col
                    )
                )
            }
            return
        }

        var detectedCells = 0
        for (r in (center.row - 1)..(center.row + 1)) {
            for (c in (center.col - 1)..(center.col + 1)) {
                val cell = _opponentBoard.value.grid[Coordinate(r, c)]
                if (cell != null && (cell.state == CellState.SHIP || cell.state == CellState.HIT)) {
                    detectedCells++
                }
            }
        }
        _tacticalAlert.value = if (detectedCells > 0) {
            "RADAR: ¡Se detectaron $detectedCells señales de navío en esa zona 3x3!"
        } else {
            "RADAR: Zona despejada (0 señales detectadas)."
        }
    }

    private fun executeAirstrike(center: Coordinate) {
        _airstrikeUses.value -= 1
        _selectedPowerUp.value = null

        val targets = listOf(
            center,
            Coordinate(center.row - 1, center.col),
            Coordinate(center.row + 1, center.col),
            Coordinate(center.row, center.col - 1),
            Coordinate(center.row, center.col + 1)
        ).filter { it.row in 0 until 10 && it.col in 0 until 10 }

        if (_isOnlineMode.value) {
            _isPlayerTurn.value = false
            _tacticalAlert.value = "BOMBARDEO EN CRUZ LANZADO (${targets.size} proyectiles)."
            viewModelScope.launch {
                targets.forEachIndexed { index, target ->
                    val cell = _opponentBoard.value.grid[target]
                    if (cell != null && cell.state == CellState.EMPTY) {
                        actionRevision++
                        val isLast = index == targets.lastIndex
                        syncService.publishAction(
                            roomCode = onlineRoomCode,
                            event = RemoteActionEvent(
                                revision = actionRevision,
                                actionType = "ATTACK",
                                row = target.row,
                                col = target.col,
                                nextTurnPlayerId = if (isLast) opponentUid else ""
                            )
                        )
                    }
                }
            }
            return
        }

        var board = _opponentBoard.value
        var hitsCount = 0
        targets.forEach { target ->
            val (nextBoard, res) = engine.processAttack(board, target)
            if (res !is AttackResult.Invalid) {
                board = nextBoard
                if (res is AttackResult.Hit || res is AttackResult.Sunk) hitsCount++
            }
        }
        _opponentBoard.value = board
        _tacticalAlert.value = "BOMBARDEO EN CRUZ: ¡$hitsCount impactos confirmados!"

        if (checkLocalEnemyDefeated()) return

        _isPlayerTurn.value = false
        scheduleCpuTurn()
    }

    private fun checkLocalEnemyDefeated(): Boolean {
        if (_opponentBoard.value.ships.all { it.isSunk }) {
            _isGameOver.value = true
            _winner.value = "Jugador 1"
            val score = calculateMatchScore(won = true)
            viewModelScope.launch {
                socialService.recordMatchResult(won = true, score = score)
            }
            return true
        }
        return false
    }

    private fun scheduleCpuTurn() {
        cpuTurnJob?.cancel()
        cpuTurnJob = viewModelScope.launch {
            delay(1100L)
            executeCpuTurn()
        }
    }

    private fun executeCpuTurn() {
        if (_isGameOver.value) return

        val targetCoord = cpuOpponent.getRandomAttackCoordinate(_playerBoard.value)
        val (updatedBoard, result) = engine.processAttack(_playerBoard.value, targetCoord)
        _playerBoard.value = updatedBoard

        if (result is AttackResult.Sunk) {
            _lastSunkShip.value = result.ship
        }

        val remainingShips = _playerBoard.value.ships.count { !it.isSunk }
        if (remainingShips == 0) {
            if (_hasNewLifeAvailable.value) {
                // Desbloquea el botón New Life para que el usuario lo active
                _isNewLifeReadyToActivate.value = true
                _tacticalAlert.value = "¡FLOTA DESTRUIDA! Pulsa el botón NEW LIFE ahora para revivir tu último barco."
            } else {
                _isGameOver.value = true
                _winner.value = "CPU"
                val score = calculateMatchScore(won = false)
                viewModelScope.launch {
                    socialService.recordMatchResult(won = false, score = score)
                }
            }
            return
        }

        _tacticalAlert.value = when (result) {
            is AttackResult.Hit -> "La CPU impactó tu flota en (${targetCoord.row + 1}, ${targetCoord.col + 1})."
            is AttackResult.Sunk -> "¡La CPU hundió tu ${(result as AttackResult.Sunk).ship.type.displayName}!"
            else -> "La CPU falló su disparo en (${targetCoord.row + 1}, ${targetCoord.col + 1})."
        }

        _isPlayerTurn.value = true
    }

    private suspend fun handleRemoteEvent(event: RemoteActionEvent) {
        when (event.actionType) {
            "ATTACK" -> {
                val targetCoord = Coordinate(event.row, event.col)
                val (updatedBoard, result) = engine.processAttack(_playerBoard.value, targetCoord)
                _playerBoard.value = updatedBoard

                val hitType = when (result) {
                    is AttackResult.Hit -> "HIT"
                    is AttackResult.Sunk -> {
                        _lastSunkShip.value = result.ship
                        "SUNK"
                    }
                    else -> "WATER"
                }

                val remainingShips = _playerBoard.value.ships.count { !it.isSunk }
                if (remainingShips == 0) {
                    if (_hasNewLifeAvailable.value) {
                        _isNewLifeReadyToActivate.value = true
                        _tacticalAlert.value = "¡FLOTA DESTRUIDA! Pulsa NEW LIFE para revivir tu último barco."
                    } else {
                        _isGameOver.value = true
                        _winner.value = "Oponente"
                        syncService.finishOnlineMatch(onlineRoomCode, opponentUid)
                        socialService.recordMatchResult(won = false, score = calculateMatchScore(false))
                    }
                }

                actionRevision++
                syncService.publishAction(
                    roomCode = onlineRoomCode,
                    event = RemoteActionEvent(
                        revision = actionRevision,
                        actionType = "ATTACK_RESULT",
                        row = event.row,
                        col = event.col,
                        hitResult = hitType,
                        sunkShipType = (result as? AttackResult.Sunk)?.ship?.type?.name.orEmpty(),
                        nextTurnPlayerId = if (event.nextTurnPlayerId.isNotBlank()) syncService.currentUid else ""
                    )
                )
                if (event.nextTurnPlayerId.isNotBlank() && !_isNewLifeReadyToActivate.value) {
                    _isPlayerTurn.value = true
                    _tacticalAlert.value = "El rival atacó (${event.row + 1}, ${event.col + 1}). ¡Tu turno!"
                }
            }

            "ATTACK_RESULT" -> {
                val coord = Coordinate(event.row, event.col)
                val updatedGrid = _opponentBoard.value.grid.toMutableMap()
                val newState = when (event.hitResult) {
                    "HIT" -> CellState.HIT
                    "SUNK" -> {
                        enemySunkShipsCount++
                        CellState.SUNK_SHIP
                    }
                    else -> CellState.WATER
                }
                updatedGrid[coord] = updatedGrid[coord]!!.copy(state = newState)
                _opponentBoard.value = _opponentBoard.value.copy(grid = updatedGrid)

                _tacticalAlert.value = when (event.hitResult) {
                    "HIT" -> "¡Impacto confirmado en (${event.row + 1}, ${event.col + 1})!"
                    "SUNK" -> "¡Navío enemigo hundido!"
                    else -> "Disparo al agua en (${event.row + 1}, ${event.col + 1})."
                }

                if (enemySunkShipsCount >= 5) {
                    _isGameOver.value = true
                    _winner.value = "Jugador 1"
                    syncService.finishOnlineMatch(onlineRoomCode, syncService.currentUid)
                    socialService.recordMatchResult(won = true, score = calculateMatchScore(true))
                }
            }

            "SURRENDER" -> {
                _isGameOver.value = true
                _winner.value = "Jugador 1 (Rival abandonó)"
                socialService.recordMatchResult(won = true, score = calculateMatchScore(true))
            }
        }
    }

    fun surrenderMatch() {
        if (_isGameOver.value) return
        cpuTurnJob?.cancel()
        _isGameOver.value = true
        _winner.value = if (_isOnlineMode.value) "Oponente" else "CPU"
        viewModelScope.launch {
            if (_isOnlineMode.value && onlineRoomCode.isNotBlank()) {
                actionRevision++
                syncService.publishAction(
                    roomCode = onlineRoomCode,
                    event = RemoteActionEvent(
                        revision = actionRevision,
                        actionType = "SURRENDER"
                    )
                )
                syncService.finishOnlineMatch(onlineRoomCode, opponentUid)
            }
            socialService.recordMatchResult(won = false, score = calculateMatchScore(false))
        }
    }

    fun consumeNewLifeEvent() {
        _triggerNewLifeEvent.value = false
        _hasNewLifeAvailable.value = false
    }

    private fun calculateMatchScore(won: Boolean): Int {
        val enemyHits = _opponentBoard.value.grid.values.count {
            it.state == CellState.HIT || it.state == CellState.SUNK_SHIP
        }
        val survivingShips = _playerBoard.value.ships.count { !it.isSunk }
        val baseScore = (enemyHits * 50) + (survivingShips * 100)
        return if (won) baseScore + 500 else baseScore
    }
}