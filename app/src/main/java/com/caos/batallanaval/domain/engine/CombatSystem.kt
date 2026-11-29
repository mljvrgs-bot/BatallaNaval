package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*

class CombatSystem(
    private val engine: NavalEngine = NavalEngine(),
    private val tokenSystem: TokenSystem = TokenSystem(),
    private val jokerSystem: JokerSystem = JokerSystem(),
    private val turnSystem: TurnSystem = TurnSystem(),
    private val stateSystem: GameStateSystem =
        GameStateSystem()
) {

    fun executeAttack(
        state: GameState,
        action: GameAction.Attack
    ): GameActionResult {

        if (state.isGameOver) {
            return failure(
                state,
                GameError.GAME_ALREADY_FINISHED
            )
        }

        val attacker = state.getPlayer(action.playerId)
            ?: return failure(
                state,
                GameError.INVALID_PLAYER
            )

        if (state.phase != GamePhase.BATTLE) {
            return failure(
                state,
                GameError.INVALID_PHASE
            )
        }

        if (!turnSystem.canPlay(state, attacker.id)) {
            return failure(
                state,
                GameError.INVALID_TURN
            )
        }

        val defenderId = state.getOpponentId(attacker.id)
            ?: return failure(
                state,
                GameError.INVALID_PLAYER
            )

        val defenderBoard = state.getBoard(defenderId)
            ?: return failure(
                state,
                GameError.INVALID_PLAYER
            )

        val token = TurnToken.fromId(action.tokenId)
            ?: return failure(
                state,
                GameError.INVALID_TOKEN
            )

        if (!tokenSystem.canUseToken(attacker, token.id)) {
            return failure(
                state,
                GameError.TOKEN_UNAVAILABLE
            )
        }

        if (!defenderBoard.isValidCoordinate(action.target)) {
            return failure(
                state,
                GameError.INVALID_COORDINATE
            )
        }

        if (!defenderBoard.canAttack(action.target)) {
            return failure(
                state,
                GameError.CELL_ALREADY_ATTACKED
            )
        }

        val initialRequest = AttackRequest(
            attackerId = attacker.id,
            defenderId = defenderId,
            token = token,
            target = action.target
        )

        val request = jokerSystem.applyJokers(
            initialRequest,
            attacker,
            defenderBoard
        )

        val coordinates = request.getValidCoordinates(
            defenderBoard
        )

        if (coordinates.isEmpty()) {
            return failure(
                state,
                GameError.INVALID_COORDINATE
            )
        }

        val events = mutableListOf<GameEvent>()

        request.appliedJokers.forEach { jokerId ->

            events.add(
                GameEvent(
                    type = GameEventType.JOKER_APPLIED,
                    playerId = attacker.id,
                    targetPlayerId = defenderId,
                    jokerId = jokerId
                )
            )
        }

        var updatedBoard = defenderBoard
        var lastSunkShip: Ship? = null
        var successfulAttacks = 0

        for (coordinate in coordinates) {

            val (newBoard, result) = engine.processAttack(
                updatedBoard,
                coordinate
            )

            when (result) {

                is AttackResult.Water -> {

                    events.add(
                        GameEvent(
                            type = GameEventType.ATTACK_MISSED,
                            playerId = attacker.id,
                            targetPlayerId = defenderId,
                            coordinate = result.coordinate
                        )
                    )
                }

                is AttackResult.Hit -> {

                    events.add(
                        GameEvent(
                            type = GameEventType.SHIP_HIT,
                            playerId = attacker.id,
                            targetPlayerId = defenderId,
                            coordinate = result.coordinate,
                            shipId = result.shipId
                        )
                    )
                }

                is AttackResult.Sunk -> {

                    lastSunkShip = result.ship

                    events.add(
                        GameEvent(
                            type = GameEventType.SHIP_SUNK,
                            playerId = attacker.id,
                            targetPlayerId = defenderId,
                            coordinate = result.coordinate,
                            shipId = result.ship.id
                        )
                    )
                }

                is AttackResult.Invalid -> {
                    continue
                }
            }

            successfulAttacks++
            updatedBoard = newBoard

            if (updatedBoard.allShipsSunk) {
                break
            }
        }

        if (successfulAttacks == 0) {
            return failure(
                state,
                GameError.INVALID_COORDINATE
            )
        }

        var updatedPlayer = tokenSystem.consumeToken(
            attacker,
            token.id
        ) ?: return failure(
            state,
            GameError.TOKEN_UNAVAILABLE
        )

        events.add(
            GameEvent(
                type = GameEventType.TOKEN_CONSUMED,
                playerId = attacker.id,
                tokenId = token.id
            )
        )

        if (tokenSystem.isInventoryEmpty(updatedPlayer)) {

            updatedPlayer = tokenSystem.replenishInventory(
                updatedPlayer
            )

            events.add(
                GameEvent(
                    type = GameEventType.TOKENS_REPLENISHED,
                    playerId = attacker.id
                )
            )
        }

        var updatedState = state
            .updatePlayer(updatedPlayer)
            .updateBoard(defenderId, updatedBoard)

        if (updatedBoard.allShipsSunk) {

            val recoveryShip = lastSunkShip

            val newLifeAvailable =
                recoveryShip != null &&
                        updatedState.canUseMechanic(
                            defenderId,
                            SpecialMechanicType.NEW_LIFE
                        )

            if (newLifeAvailable && recoveryShip != null) {

                updatedState = updatedState.copy(
                    phase = GamePhase.NEW_LIFE,
                    currentTurnPlayerId = null,
                    pendingRecovery = PendingRecovery(
                        playerId = defenderId,
                        opponentId = attacker.id,
                        ship = recoveryShip
                    ),
                    extraTurns = emptyMap()
                )

                events.add(
                    GameEvent(
                        type = GameEventType.NEW_LIFE_AVAILABLE,
                        playerId = defenderId,
                        targetPlayerId = attacker.id,
                        shipId = recoveryShip.id,
                        mechanic = SpecialMechanicType.NEW_LIFE
                    )
                )

            } else {

                updatedState = stateSystem.finishGame(
                    updatedState,
                    attacker.id
                )

                events.add(
                    GameEvent(
                        type = GameEventType.GAME_FINISHED,
                        playerId = attacker.id,
                        targetPlayerId = defenderId
                    )
                )
            }

        } else {

            val previousTurn =
                updatedState.currentTurnPlayerId

            updatedState = turnSystem.nextTurn(
                updatedState
            )

            val nextPlayerId =
                updatedState.currentTurnPlayerId

            if (nextPlayerId != null &&
                nextPlayerId != previousTurn
            ) {

                events.add(
                    GameEvent(
                        type = GameEventType.TURN_CHANGED,
                        playerId = nextPlayerId
                    )
                )
            }
        }

        return GameActionResult.Success(
            state = updatedState,
            events = events.toList()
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