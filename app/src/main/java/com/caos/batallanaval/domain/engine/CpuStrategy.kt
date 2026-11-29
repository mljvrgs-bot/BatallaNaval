package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*
import kotlin.random.Random

class CpuStrategy(
    private val random: Random = Random.Default
) {

    fun chooseMechanic(
        state: GameState,
        cpuId: String
    ): GameAction.ActivateMechanic? {

        val player = state.getPlayer(cpuId)
            ?: return null

        if (!player.isCpu || !state.isTurnOf(cpuId)) {
            return null
        }

        val availableTokens = TurnToken.getAll().sumOf {
            player.getTokenQuantity(it.id).toLong()
        }

        // Refuerzo
        if (
            availableTokens <= 2 &&
            state.canUseMechanic(
                cpuId,
                SpecialMechanicType.REINFORCEMENT
            )
        ) {
            return GameAction.ActivateMechanic(
                cpuId,
                SpecialMechanicType.REINFORCEMENT
            )
        }

        // Radar
        if (
            state.canUseMechanic(
                cpuId,
                SpecialMechanicType.RADAR
            )
        ) {

            val target = chooseRadarTarget(
                state,
                cpuId
            )

            if (target != null) {
                return GameAction.ActivateMechanic(
                    playerId = cpuId,
                    mechanic = SpecialMechanicType.RADAR,
                    target = target
                )
            }
        }

        // Doble turno
        if (
            availableTokens >= 2 &&
            (state.extraTurns[cpuId] ?: 0) == 0 &&
            state.canUseMechanic(
                cpuId,
                SpecialMechanicType.DOUBLE_TURN
            )
        ) {
            return GameAction.ActivateMechanic(
                cpuId,
                SpecialMechanicType.DOUBLE_TURN
            )
        }

        return null
    }

    fun chooseRadarTarget(
        state: GameState,
        cpuId: String
    ): Coordinate? {

        val board = state.getOpponentBoard(cpuId)
            ?: return null

        val revealed = state.revealedCoordinates[cpuId]
            .orEmpty()

        val unknown = board.grid.keys.filter {
            !board.isAttacked(it) &&
                    it !in revealed
        }.toSet()

        if (unknown.isEmpty()) {
            return null
        }

        return board.grid.keys
            .shuffled(random)
            .maxByOrNull { center ->

                val zone = center.adjacentNeighbors(
                    board.size
                ) + center

                zone.count { it in unknown }
            }
    }

    fun chooseAttackTarget(
        state: GameState,
        cpuId: String
    ): Coordinate? {

        val board = state.getOpponentBoard(cpuId)
            ?: return null

        val available = board
            .getAvailableAttackCoordinates()

        if (available.isEmpty()) {
            return null
        }

        val revealed = state.revealedCoordinates[cpuId]
            .orEmpty()

        // Priorizar barcos descubiertos mediante Radar.
        val discoveredShips = available.filter {
            it in revealed &&
                    board.getCell(it)?.state == CellState.SHIP
        }

        if (discoveredShips.isNotEmpty()) {
            return discoveredShips.random(random)
        }

        // Buscar alrededor de impactos no hundidos.
        val hitNeighbors = board.grid.values
            .filter {
                it.state == CellState.HIT &&
                        it.shipId != null
            }
            .flatMap {
                it.coordinate.orthogonalNeighbors(board.size)
            }
            .distinct()
            .filter { it in available }

        if (hitNeighbors.isNotEmpty()) {
            return hitNeighbors.random(random)
        }

        // Evitar agua descubierta mediante Radar.
        val unexplored = available.filter {
            it !in revealed
        }

        if (unexplored.isNotEmpty()) {
            return unexplored.random(random)
        }

        return available.random(random)
    }
}