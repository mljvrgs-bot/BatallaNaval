package com.caos.batallanaval.viewmodel

import com.caos.batallanaval.domain.engine.GameEngine
import com.caos.batallanaval.domain.model.*
import com.caos.batallanaval.domain.repository.GameRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One instance per match; inject the same instance into all four ViewModels. */
class GameSession(
    private val repository: GameRepository? = null,
    private val engine: GameEngine = GameEngine(),
    initialState: GameState? = null
) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow(initialState)
    val state = _state.asStateFlow()
    private val _error = MutableStateFlow<GameError?>(null)
    val error = _error.asStateFlow()
    private val _storageError = MutableStateFlow(false)
    val storageError = _storageError.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _events = MutableStateFlow<List<GameEvent>>(emptyList())
    val events = _events.asStateFlow()

    val playerId: String get() = state.value?.players?.values
        ?.firstOrNull { !it.isCpu }?.id ?: GameState.LOCAL_PLAYER_ID

    suspend fun startLocal(name: String): Boolean = locked {
        if (name.isBlank()) return@locked false
        commit(engine.createLocalGame(name), emptyList())
    }

    suspend fun restore(gameId: String): Boolean = locked {
        val saved = repository?.getGameState(gameId) ?: return@locked false
        if (!saved.isLocal) return@locked false
        _state.value = saved
        _events.value = emptyList()
        advanceCpu()
    }

    suspend fun savedGames(): List<GameState> = mutex.withLock {
        repository?.getSavedLocalGames().orEmpty()
    }

    suspend fun dispatch(action: GameAction): Boolean = locked {
        val current = _state.value ?: return@locked false
        if (!current.isLocal || action.playerId != playerId) return@locked false
        when (val result = engine.execute(current, action)) {
            is GameActionResult.Failure -> { _error.value = result.error; false }
            is GameActionResult.Success -> {
                if (!commit(result.state, result.events)) false else advanceCpu()
            }
        }
    }

    suspend fun resumeCpu(): Boolean = locked { advanceCpu() }

    private suspend fun advanceCpu(): Boolean {
        repeat(16) {
            val current = _state.value ?: return false
            val cpu = current.players.values.firstOrNull { it.isCpu } ?: return true
            val recovery = current.pendingRecovery
            val result = when {
                current.phase == GamePhase.BATTLE &&
                        current.isTurnOf(cpu.id) ->
                    engine.executeCpuStep(current)
                current.phase == GamePhase.NEW_LIFE && recovery != null &&
                    ((recovery.playerId == cpu.id && (!recovery.isActivated || !recovery.recoveredShipPlaced)) ||
                     (recovery.opponentId == cpu.id && recovery.isActivated && !recovery.opponentPlacementConfirmed)) ->
                    engine.executeCpuRecovery(current)
                else -> return true
            }
            when (result) {
                is GameActionResult.Failure -> { _error.value = result.error; return false }
                is GameActionResult.Success -> if (!commit(result.state, _events.value + result.events)) return false
            }
        }
        _error.value = GameError.INVALID_TURN
        return false
    }

    private suspend fun commit(next: GameState, events: List<GameEvent>): Boolean {
        // Persist before exposing a new revision. A failed write preserves the previous state.
        repository?.saveGameState(next)
        _state.value = next
        _events.value = events
        return true
    }

    private suspend fun locked(block: suspend () -> Boolean): Boolean = mutex.withLock {
        _busy.value = true
        _error.value = null
        _storageError.value = false
        try { block() }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { _storageError.value = true; false }
        finally { _busy.value = false }
    }

    companion object {
        // Temporary compatibility for old screen constructors; not persistent or shared.
        fun preview(): GameSession {
            val engine = GameEngine()
            return GameSession(engine = engine, initialState = engine.createLocalGame("Jugador"))
        }
    }
}
