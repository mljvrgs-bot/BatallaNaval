package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*
import com.caos.batallanaval.domain.mechanics.*

class GameEngine(
    private val placement: ShipPlacementSystem =
        ShipPlacementSystem(),
    private val games: GameStateSystem =
        GameStateSystem(),
    private val combat: CombatSystem =
        CombatSystem(),
    private val mechanics: MechanicManager =
        MechanicManager(),
    private val newLife: NewLifeMechanic =
        NewLifeMechanic(),
    private val cpu: CpuOpponent =
        CpuOpponent(),
    private val jokerAssignment: JokerAssignmentSystem =
        JokerAssignmentSystem(),
    private val cpuStrategy: CpuStrategy =
        CpuStrategy()
) {

    fun createLocalGame(
        playerName: String,
        playerId: String = GameState.LOCAL_PLAYER_ID
    ): GameState {

        val player = Player(
            id = playerId,
            name = playerName
        )

        val state = games.createGame(
            mode = GameMode.LOCAL,
            player = player
        )

        val prepared = cpu.prepareCpu(state, games)

        return jokerAssignment.assignToPlayers(prepared)
    }

    fun createOnlineGame(
        player: Player,
        gameId: String
    ): GameState {

        val state = games.createGame(
            mode = GameMode.ONLINE,
            player = player,
            gameId = gameId
        )

        return jokerAssignment.assignToPlayers(state)
    }

    fun joinOnlineGame(
        state: GameState,
        player: Player
    ): GameActionResult {

        val updated = games.joinGame(
            state,
            player
        ) ?: return failure(
            state,
            GameError.INVALID_PLAYER
        )

        val assigned = jokerAssignment.assignToPlayers(updated)

        return GameActionResult.Success(
            state = assigned.nextRevision()
        )
    }

    fun execute(
        state: GameState,
        action: GameAction
    ): GameActionResult {

        if (state.isGameOver) {
            return failure(
                state,
                GameError.GAME_ALREADY_FINISHED
            )
        }

        if (action.playerId !in state.players) {
            return failure(
                state,
                GameError.INVALID_PLAYER
            )
        }

        val result = when (action) {

            is GameAction.PlaceShip ->
                placeShip(state, action)

            is GameAction.RemoveShip ->
                removeShip(state, action)

            is GameAction.ConfirmPlacement ->
                confirmPlacement(state, action.playerId)

            is GameAction.Attack ->
                combat.executeAttack(state, action)

            is GameAction.ActivateMechanic ->
                mechanics.execute(state, action)

            is GameAction.RecoverShip ->
                newLife.recoverShip(state, action)

            is GameAction.DeclineNewLife ->
                newLife.decline(state, action.playerId)

            is GameAction.AbandonGame ->
                abandonGame(state, action.playerId)
        }

        return when (result) {

            is GameActionResult.Success ->
                result.copy(
                    state = result.state.nextRevision()
                )

            is GameActionResult.Failure ->
                result
        }
    }

    private fun canModifyPlacement(
        state: GameState,
        playerId: String
    ): Boolean {

        val player = state.getPlayer(playerId)
            ?: return false

        if (player.isReady) {
            return false
        }

        if (state.phase == GamePhase.PLACEMENT) {
            return true
        }

        val pending = state.pendingRecovery

        return state.phase == GamePhase.NEW_LIFE &&
                pending != null &&
                pending.isActivated &&
                pending.opponentId == playerId &&
                !pending.opponentPlacementConfirmed
    }

    private fun placeShip(
        state: GameState,
        action: GameAction.PlaceShip
    ): GameActionResult {

        if (!canModifyPlacement(state, action.playerId)) {
            return failure(
                state,
                GameError.INVALID_PHASE
            )
        }

        if (action.shipId.isBlank()) {
            return failure(
                state,
                GameError.INVALID_SHIP
            )
        }

        val board = state.getBoard(action.playerId)
            ?: return failure(
                state,
                GameError.INVALID_PLAYER
            )

        val ship = Ship(
            id = action.shipId,
            type = action.shipType,
            orientation = action.orientation
        )

        val updatedBoard = placement.placeShip(
            board,
            ship,
            action.coordinate
        ) ?: return failure(
            state,
            GameError.INVALID_PLACEMENT
        )

        return GameActionResult.Success(
            state = state.updateBoard(
                action.playerId,
                updatedBoard
            ),
            events = listOf(
                GameEvent(
                    type = GameEventType.SHIP_PLACED,
                    playerId = action.playerId,
                    shipId = ship.id,
                    coordinate = action.coordinate
                )
            )
        )
    }

    private fun removeShip(
        state: GameState,
        action: GameAction.RemoveShip
    ): GameActionResult {

        if (!canModifyPlacement(state, action.playerId)) {
            return failure(
                state,
                GameError.INVALID_PHASE
            )
        }

        val board = state.getBoard(action.playerId)
            ?: return failure(
                state,
                GameError.INVALID_PLAYER
            )

        val updatedBoard = placement.removeShip(
            board,
            action.shipId
        ) ?: return failure(
            state,
            GameError.INVALID_SHIP
        )

        return GameActionResult.Success(
            state = state.updateBoard(
                action.playerId,
                updatedBoard
            ),
            events = listOf(
                GameEvent(
                    type = GameEventType.SHIP_REMOVED,
                    playerId = action.playerId,
                    shipId = action.shipId
                )
            )
        )
    }

    private fun confirmPlacement(
        state: GameState,
        playerId: String
    ): GameActionResult {

        if (state.phase == GamePhase.NEW_LIFE) {
            return newLife.confirmOpponentPlacement(
                state,
                playerId
            )
        }

        if (state.phase != GamePhase.PLACEMENT) {
            return failure(
                state,
                GameError.INVALID_PHASE
            )
        }

        if (state.getPlayer(playerId)?.isReady == true) {
            return failure(
                state,
                GameError.PLAYER_ALREADY_READY
            )
        }

        val updated = games.confirmPlacement(
            state,
            playerId
        ) ?: return failure(
            state,
            GameError.FLEET_INCOMPLETE
        )

        val events = mutableListOf(
            GameEvent(
                type = GameEventType.PLAYER_READY,
                playerId = playerId
            )
        )

        if (updated.phase == GamePhase.BATTLE) {

            events.add(
                GameEvent(
                    type = GameEventType.BATTLE_STARTED,
                    playerId = playerId
                )
            )

            updated.currentTurnPlayerId?.let { firstPlayer ->
                events.add(
                    GameEvent(
                        type = GameEventType.TURN_CHANGED,
                        playerId = firstPlayer
                    )
                )
            }
        }

        return GameActionResult.Success(
            state = updated,
            events = events
        )
    }

    private fun abandonGame(
        state: GameState,
        playerId: String
    ): GameActionResult {

        val updated = games.abandonGame(
            state,
            playerId
        ) ?: return failure(
            state,
            GameError.INVALID_PLAYER
        )

        val events = mutableListOf(
            GameEvent(
                type = GameEventType.GAME_ABANDONED,
                playerId = playerId
            )
        )

        updated.winnerId?.let { winnerId ->
            events.add(
                GameEvent(
                    type = GameEventType.GAME_FINISHED,
                    playerId = winnerId
                )
            )
        }

        return GameActionResult.Success(
            state = updated,
            events = events
        )
    }

    fun executeCpuTurn(
        state: GameState
    ): GameActionResult {

        if (
            state.mode != GameMode.LOCAL ||
            state.phase != GamePhase.BATTLE
        ) {
            return failure(
                state,
                GameError.INVALID_PHASE
            )
        }

        val cpuPlayer = state.players.values
            .firstOrNull { it.isCpu }
            ?: return failure(
                state,
                GameError.INVALID_PLAYER
            )

        if (!state.isTurnOf(cpuPlayer.id)) {
            return failure(
                state,
                GameError.INVALID_TURN
            )
        }

        val action = cpu.createAttackAction(
            state,
            cpuPlayer.id
        ) ?: return failure(
            state,
            GameError.TOKEN_UNAVAILABLE
        )

        val strategicTarget = cpuStrategy.chooseAttackTarget(
            state,
            cpuPlayer.id
        ) ?: action.target

        return execute(
            state,
            action.copy(target = strategicTarget)
        )
    }

    fun executeCpuStep(
        state: GameState
    ): GameActionResult {

        if (
            state.mode != GameMode.LOCAL ||
            state.phase != GamePhase.BATTLE
        ) {
            return failure(
                state,
                GameError.INVALID_PHASE
            )
        }

        val cpuPlayer = state.players.values
            .firstOrNull { it.isCpu }
            ?: return failure(
                state,
                GameError.INVALID_PLAYER
            )

        if (!state.isTurnOf(cpuPlayer.id)) {
            return failure(
                state,
                GameError.INVALID_TURN
            )
        }

        val mechanic = cpuStrategy.chooseMechanic(
            state,
            cpuPlayer.id
        )

        if (mechanic != null) {

            val result = execute(
                state,
                mechanic
            )

            if (result is GameActionResult.Success) {
                return result
            }
        }

        return executeCpuTurn(state)
    }

    fun executeCpuRecovery(
        state: GameState
    ): GameActionResult {

        if (state.mode != GameMode.LOCAL ||
            state.phase != GamePhase.NEW_LIFE
        ) {
            return failure(
                state,
                GameError.INVALID_PHASE
            )
        }

        val pending = state.pendingRecovery
            ?: return failure(
                state,
                GameError.RECOVERY_NOT_AVAILABLE
            )

        val cpuPlayer = state.players.values
            .firstOrNull { it.isCpu }
            ?: return failure(
                state,
                GameError.INVALID_PLAYER
            )

        if (pending.playerId == cpuPlayer.id) {

            if (!pending.isActivated) {

                return execute(
                    state,
                    GameAction.ActivateMechanic(
                        playerId = cpuPlayer.id,
                        mechanic = SpecialMechanicType.NEW_LIFE
                    )
                )
            }

            if (!pending.recoveredShipPlaced) {

                val board = state.getBoard(cpuPlayer.id)
                    ?: return failure(
                        state,
                        GameError.INVALID_PLAYER
                    )

                for (coordinate in board.grid.keys) {

                    for (orientation in Orientation.entries) {

                        val result = execute(
                            state,
                            GameAction.RecoverShip(
                                playerId = cpuPlayer.id,
                                coordinate = coordinate,
                                orientation = orientation
                            )
                        )

                        if (result is GameActionResult.Success) {
                            return result
                        }
                    }
                }

                return failure(
                    state,
                    GameError.INVALID_PLACEMENT
                )
            }
        }

        if (pending.opponentId == cpuPlayer.id &&
            pending.isActivated &&
            !pending.opponentPlacementConfirmed
        ) {

            val generatedBoard = cpu.generateCpuBoard()

            val prepared = state.updateBoard(
                cpuPlayer.id,
                generatedBoard
            )

            val result = newLife.confirmOpponentPlacement(
                prepared,
                cpuPlayer.id
            )

            return when (result) {

                is GameActionResult.Success ->
                    result.copy(
                        state = result.state.nextRevision()
                    )

                is GameActionResult.Failure ->
                    failure(state, result.error)
            }
        }

        return failure(
            state,
            GameError.RECOVERY_NOT_AVAILABLE
        )
    }

    private fun failure(
        state: GameState,
        error: GameError
    ): GameActionResult.Failure {

        return GameActionResult.Failure(
            state = state,
            error = error
        )
    }
}