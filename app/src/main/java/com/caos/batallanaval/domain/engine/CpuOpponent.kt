package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*
import kotlin.random.Random

class CpuOpponent(
    private val engine: NavalEngine = NavalEngine(),
    private val random: Random = Random.Default,
    private val placementSystem: ShipPlacementSystem =
        ShipPlacementSystem()
) {

    fun generateCpuBoard(): Board {

        var board = Board()

        ShipType.entries.forEachIndexed { index, type ->

            val candidates = board.grid.keys.flatMap { start ->

                Orientation.entries.mapNotNull { orientation ->

                    val ship = Ship(
                        id = "cpu_ship_$index",
                        type = type,
                        orientation = orientation
                    )

                    if (engine.validateShipPlacement(
                            board,
                            ship,
                            start
                        )
                    ) {
                        ship to start
                    } else {
                        null
                    }
                }
            }

            if (candidates.isEmpty()) {
                return generateFallbackBoard()
            }

            val (ship, start) = candidates.random(random)

            board = placementSystem.placeShip(
                board,
                ship,
                start
            ) ?: return generateFallbackBoard()
        }

        return board
    }

    private fun generateFallbackBoard(): Board {

        var board = Board()

        ShipType.entries.forEachIndexed { index, type ->

            val ship = Ship(
                id = "cpu_ship_$index",
                type = type,
                orientation = Orientation.HORIZONTAL
            )

            board = checkNotNull(
                placementSystem.placeShip(
                    board,
                    ship,
                    Coordinate(index, 0)
                )
            )
        }

        return board
    }

    fun chooseAttackCoordinate(
        playerBoard: Board
    ): Coordinate? {

        return playerBoard
            .getAvailableAttackCoordinates()
            .randomOrNull(random)
    }

    fun getRandomAttackCoordinate(
        playerBoard: Board
    ): Coordinate {

        return chooseAttackCoordinate(playerBoard)
            ?: Coordinate(-1, -1)
    }

    fun prepareCpu(
        state: GameState,
        stateSystem: GameStateSystem = GameStateSystem()
    ): GameState {

        if (state.mode != GameMode.LOCAL ||
            state.phase != GamePhase.PLACEMENT
        ) {
            return state
        }

        val cpu = state.players.values.firstOrNull {
            it.isCpu
        } ?: return state

        if (cpu.isReady) {
            return state
        }

        val updatedState = state.updateBoard(
            cpu.id,
            generateCpuBoard()
        )

        return stateSystem.confirmPlacement(
            updatedState,
            cpu.id
        ) ?: state
    }

    fun createAttackAction(
        state: GameState,
        cpuId: String
    ): GameAction.Attack? {

        val cpu = state.getPlayer(cpuId)
            ?: return null

        if (!cpu.isCpu || !state.isTurnOf(cpuId)) {
            return null
        }

        val opponentBoard = state.getOpponentBoard(cpuId)
            ?: return null

        val target = chooseAttackCoordinate(opponentBoard)
            ?: return null

        val token = TurnToken.getAll().firstOrNull { token ->

            cpu.hasToken(token.id) &&
                    token.getTargetCoordinates(target).any {
                        opponentBoard.canAttack(it)
                    }

        } ?: return null

        return GameAction.Attack(
            playerId = cpuId,
            tokenId = token.id,
            target = target
        )
    }
}