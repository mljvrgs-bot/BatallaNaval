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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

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

    private val _activeMechanics = MutableStateFlow<List<String>>(emptyList())
    val activeMechanics: StateFlow<List<String>> = _activeMechanics

    private var onlineRoomCode: String = ""
    private var opponentUid: String = ""
    private var isHostPlayer: Boolean = true
    private var actionRevision: Int = 0
    private var enemySunkShipsCount: Int = 0
    private var syncJob: Job? = null
    private var roomStatusJob: Job? = null

    /**
     * Inicializa partida LOCAL contra CPU
     */
    fun initMatch(playerBoard: Board, cpuBoard: Board) {
        syncJob?.cancel()
        roomStatusJob?.cancel()
        _isOnlineMode.value = false
        _isWaitingOpponentBoard.value = false
        onlineRoomCode = ""
        _playerBoard.value = playerBoard
        _opponentBoard.value = cpuBoard
        _isPlayerTurn.value = true
        _lastSunkShip.value = null
        _hasNewLifeAvailable.value = true
        _triggerNewLifeEvent.value = false
        _isGameOver.value = false
        _winner.value = null
    }

    /**
     * Inicializa partida ONLINE sincronizada con Firebase Realtime Database
     */
    fun initOnlineMatch(
        roomCode: String,
        playerBoard: Board,
        isHost: Boolean,
        opponentId: String,
        sharedMechanics: List<String>
    ) {
        syncJob?.cancel()
        roomStatusJob?.cancel()
        _isOnlineMode.value = true
        _isWaitingOpponentBoard.value = true
        onlineRoomCode = roomCode
        isHostPlayer = isHost
        opponentUid = opponentId
        actionRevision = 0
        enemySunkShipsCount = 0

        _playerBoard.value = playerBoard
        _opponentBoard.value = Board() // Tablero oculto del rival
        _activeMechanics.value = sharedMechanics
        _isPlayerTurn.value = isHost
        _lastSunkShip.value = null
        _hasNewLifeAvailable.value = true
        _triggerNewLifeEvent.value = false
        _isGameOver.value = false
        _winner.value = null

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

    fun attackOpponent(coord: Coordinate) {
        if (!_isPlayerTurn.value || _isGameOver.value || _isWaitingOpponentBoard.value) return

        if (_isOnlineMode.value) {
            val cell = _opponentBoard.value.grid[coord] ?: return
            if (cell.state != CellState.EMPTY) return

            _isPlayerTurn.value = false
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

        if (_opponentBoard.value.ships.all { it.isSunk }) {
            _isGameOver.value = true
            _winner.value = "Jugador 1"
            val score = calculateMatchScore(won = true)
            viewModelScope.launch {
                socialService.recordMatchResult(won = true, score = score)
            }
            return
        }

        _isPlayerTurn.value = false
        executeCpuTurn()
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
                        _triggerNewLifeEvent.value = true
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
                        nextTurnPlayerId = syncService.currentUid
                    )
                )
                _isPlayerTurn.value = true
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
                _triggerNewLifeEvent.value = true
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

        _isPlayerTurn.value = true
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