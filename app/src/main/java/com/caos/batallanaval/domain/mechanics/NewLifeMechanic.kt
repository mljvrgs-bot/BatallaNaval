package com.caos.batallanaval.domain.mechanics

import com.caos.batallanaval.domain.engine.GameStateSystem
import com.caos.batallanaval.domain.engine.ShipPlacementSystem
import com.caos.batallanaval.domain.model.*

class NewLifeMechanic(
    private val placement: ShipPlacementSystem = ShipPlacementSystem(),
    private val games: GameStateSystem = GameStateSystem()
) {
    // Legacy methods used by NewLifeViewModel.
    fun canActivate(remainingShipsCount: Int, isMechanicAvailable: Boolean): Boolean =
        remainingShipsCount == 0 && isMechanicAvailable

    fun resetOpponentBoard(opponentBoard: Board): Board = opponentBoard.reset()

    fun prepareRecoveredShip(lastSunkShip: Ship): Ship = lastSunkShip.resetPlacement()

    fun activate(state: GameState, playerId: String): GameActionResult {
        val pending = state.pendingRecovery
        val player = state.getPlayer(playerId)
        if (state.phase != GamePhase.NEW_LIFE || pending == null || player == null ||
            pending.playerId != playerId || pending.isActivated ||
            !state.canUseMechanic(playerId, SpecialMechanicType.NEW_LIFE)) return unavailable(state)
        val board = state.getBoard(playerId) ?: return unavailable(state)
        val opponentBoard = state.getBoard(pending.opponentId) ?: return unavailable(state)
        val opponent = state.getPlayer(pending.opponentId) ?: return unavailable(state)
        val sunk = board.getShipById(pending.ship.id) ?: return unavailable(state)
        if (!board.allShipsSunk || !sunk.isSunk || sunk != pending.ship ||
            state.getOpponentId(playerId) != pending.opponentId) return unavailable(state)

        val grid = board.grid.toMutableMap()
        sunk.positions.forEach { grid[it] = Cell(it, CellState.SUNK_SHIP) }
        val ownBoard = board.copy(grid = grid.toMap(), ships = board.ships.filterNot { it.id == sunk.id })
        val updated = state.updateBoard(playerId, ownBoard)
            .updateBoard(opponent.id, resetOpponentBoard(opponentBoard))
            .updatePlayer(player.copy(usedMechanics = player.usedMechanics + SpecialMechanicType.NEW_LIFE))
            .updatePlayer(opponent.copy(isReady = false))
            .copy(pendingRecovery = pending.activate(), revealedCoordinates = emptyMap(),
                extraTurns = emptyMap(), currentTurnPlayerId = null)
        return GameActionResult.Success(updated, listOf(
            GameEvent(GameEventType.MECHANIC_ACTIVATED, playerId, mechanic = SpecialMechanicType.NEW_LIFE),
            GameEvent(GameEventType.BOARD_RESET, playerId, targetPlayerId = opponent.id)
        ))
    }

    fun recoverShip(state: GameState, action: GameAction.RecoverShip): GameActionResult {
        val pending = state.pendingRecovery
        if (state.phase != GamePhase.NEW_LIFE || pending == null || !pending.isActivated ||
            pending.playerId != action.playerId || pending.recoveredShipPlaced) return unavailable(state)
        val board = state.getBoard(action.playerId) ?: return unavailable(state)
        val ship = prepareRecoveredShip(pending.ship).copy(orientation = action.orientation)
        val positions = placement.calculateCoordinates(action.coordinate, ship.size, ship.orientation)
        fun isFreshPlacement(cells: List<Coordinate>): Boolean = cells.all {
            board.isValidCoordinate(it) && board.getCell(it)?.state == CellState.EMPTY && !board.isOccupied(it)
        }
        val isOriginalPlacement = positions.toSet() == pending.ship.positions.toSet() &&
            positions.all { board.getCell(it)?.state == CellState.SUNK_SHIP && !board.isOccupied(it) }
        // If every fresh placement is blocked, allow the last ship's original cells only.
        // This is a recovery-specific fallback, not a normal combat repair.
        val hasFreshPlacement = if (isOriginalPlacement) board.grid.keys.any { start ->
            Orientation.entries.any { orientation ->
                isFreshPlacement(placement.calculateCoordinates(start, ship.size, orientation))
            }
        } else false
        if (board.getShipById(ship.id) != null ||
            (!isFreshPlacement(positions) && !(isOriginalPlacement && !hasFreshPlacement))) {
            return GameActionResult.Failure(state, GameError.INVALID_PLACEMENT)
        }
        val recovered = ship.copy(positions = positions)
        val grid = board.grid + positions.associateWith { Cell(it, CellState.SHIP, recovered.id) }
        val updated = state.updateBoard(action.playerId, board.copy(grid = grid, ships = board.ships + recovered))
            .copy(pendingRecovery = pending.confirmRecoveredShipPlacement())
        return resumeIfComplete(updated, listOf(GameEvent(GameEventType.SHIP_RECOVERED,
            action.playerId, shipId = recovered.id)))
    }

    fun confirmOpponentPlacement(state: GameState, playerId: String): GameActionResult {
        val pending = state.pendingRecovery
        if (state.phase != GamePhase.NEW_LIFE || pending == null || !pending.isActivated ||
            pending.opponentId != playerId || pending.opponentPlacementConfirmed) return unavailable(state)
        val player = state.getPlayer(playerId) ?: return unavailable(state)
        val board = state.getBoard(playerId) ?: return unavailable(state)
        if (board.size != Board.DEFAULT_SIZE || !placement.isPlacementComplete(board))
            return GameActionResult.Failure(state, GameError.FLEET_INCOMPLETE)
        val updated = state.updatePlayer(player.copy(isReady = true))
            .copy(pendingRecovery = pending.confirmOpponentPlacement())
        return resumeIfComplete(updated, listOf(GameEvent(GameEventType.PLAYER_READY, playerId)))
    }

    fun decline(state: GameState, playerId: String): GameActionResult {
        val pending = state.pendingRecovery
        if (state.phase != GamePhase.NEW_LIFE || pending == null || pending.isActivated ||
            pending.playerId != playerId || pending.opponentId !in state.players) return unavailable(state)
        val updated = games.finishGame(state, pending.opponentId)
        return GameActionResult.Success(updated, listOf(GameEvent(GameEventType.GAME_FINISHED,
            pending.opponentId, targetPlayerId = playerId)))
    }

    private fun resumeIfComplete(state: GameState, events: List<GameEvent>): GameActionResult.Success {
        val pending = checkNotNull(state.pendingRecovery)
        if (!pending.isComplete) return GameActionResult.Success(state, events)
        return GameActionResult.Success(state.copy(phase = GamePhase.BATTLE,
            currentTurnPlayerId = pending.playerId, pendingRecovery = null),
            events + GameEvent(GameEventType.TURN_CHANGED, pending.playerId))
    }

    private fun unavailable(state: GameState) =
        GameActionResult.Failure(state, GameError.RECOVERY_NOT_AVAILABLE)
}
