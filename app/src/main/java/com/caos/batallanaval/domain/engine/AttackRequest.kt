package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*

data class AttackRequest(
    val attackerId: String,
    val defenderId: String,
    val token: TurnToken,
    val target: Coordinate,
    val coordinates: List<Coordinate> =
        token.getTargetCoordinates(target),
    val appliedJokers: Set<String> = emptySet()
) {

    init {
        require(attackerId.isNotBlank())
        require(defenderId.isNotBlank())
        require(attackerId != defenderId)
    }

    fun addCoordinate(
        coordinate: Coordinate
    ): AttackRequest {

        if (coordinate in coordinates) {
            return this
        }

        return copy(
            coordinates = coordinates + coordinate
        )
    }

    fun markJokerApplied(
        jokerId: String
    ): AttackRequest {

        return copy(
            appliedJokers = appliedJokers + jokerId
        )
    }

    fun getValidCoordinates(
        board: Board
    ): List<Coordinate> {

        return coordinates
            .distinct()
            .filter { board.canAttack(it) }
    }
}