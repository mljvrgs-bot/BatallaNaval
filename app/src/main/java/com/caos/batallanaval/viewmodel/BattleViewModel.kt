package com.caos.batallanaval.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caos.batallanaval.domain.model.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class BattleViewModel(private val session: GameSession = GameSession.preview()) : ViewModel() {
    val state = session.state
    val busy = session.busy
    val error = session.error
    val storageError = session.storageError
    val events = session.events
    private val _selectedToken = MutableStateFlow(TurnToken.BasicAttack.id)
    val selectedToken = _selectedToken.asStateFlow()
    private fun <T> observe(initial: T, transform: (GameState?) -> T) =
        state.map(transform).stateIn(viewModelScope, SharingStarted.Eagerly, initial)
    val playerBoard = observe(Board()) { it?.getBoard(session.playerId) ?: Board() }
    // Do not expose unhit enemy ships to the UI. Radar reveals only marked cells.
    val opponentBoard = observe(Board()) { s ->
        val board = s?.getOpponentBoard(session.playerId) ?: Board()
        val revealed = s?.revealedCoordinates?.get(session.playerId).orEmpty()
        board.copy(ships = emptyList(), grid = board.grid.mapValues { (coord, cell) ->
            if (cell.state == CellState.SHIP && coord !in revealed) Cell(coord)
            else cell.copy(shipId = null)
        })
    }
    val isPlayerTurn = observe(false) { it?.isTurnOf(session.playerId) == true }
    val isGameOver = observe(false) { it?.isGameOver == true }
    val winner = observe<String?>(null) { s -> s?.winnerId?.let { s.players[it]?.name } }
    val lastSunkShip = observe<Ship?>(null) { it?.pendingRecovery?.ship }
    val hasNewLifeAvailable = observe(false) { it?.canUseMechanic(session.playerId, SpecialMechanicType.NEW_LIFE) == true }
    val triggerNewLifeEvent = observe(false) { it?.phase == GamePhase.NEW_LIFE }
    // Legacy screen invokes this; navigation will be phase-driven in block 11.
    fun consumeNewLifeEvent() = Unit
    fun selectToken(tokenId: String) { if (TurnToken.fromId(tokenId) != null) _selectedToken.value = tokenId }
    fun attackOpponent(coord: Coordinate) {
        if (busy.value) return
        val token = selectedToken.value
        viewModelScope.launch { session.dispatch(GameAction.Attack(session.playerId, token, coord)) }
    }
    fun activateMechanic(type: SpecialMechanicType, target: Coordinate? = null, shipId: String? = null) =
        viewModelScope.launch { session.dispatch(GameAction.ActivateMechanic(session.playerId, type, target, shipId)) }
    fun abandon() = viewModelScope.launch { session.dispatch(GameAction.AbandonGame(session.playerId)) }
    fun resumeCpu() = viewModelScope.launch { session.resumeCpu() }
}
