package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*

class ImprovedArtilleryInterceptor : AttackInterceptor {

    override fun intercept(
        request: AttackRequest,
        attacker: Player,
        defenderBoard: Board
    ): AttackRequest {

        val jokerId = Joker.ImprovedArtillery.id

        if (!attacker.hasJoker(jokerId)) {
            return request
        }

        if (jokerId in request.appliedJokers) {
            return request
        }

        if (request.token.id != TurnToken.BasicAttack.id) {
            return request
        }

        val extraCoordinate = request.target
            .orthogonalNeighbors(defenderBoard.size)
            .firstOrNull { coordinate ->

                coordinate !in request.coordinates &&
                        defenderBoard.canAttack(coordinate)
            } ?: return request

        return request
            .addCoordinate(extraCoordinate)
            .markJokerApplied(jokerId)
    }
}

class JokerSystem(
    private val interceptors: List<AttackInterceptor> =
        listOf(ImprovedArtilleryInterceptor())
) {

    fun activateJoker(
        player: Player,
        jokerId: String
    ): Player? {

        if (Joker.fromId(jokerId) == null) {
            return null
        }

        return player.copy(
            activeJokers = player.activeJokers + jokerId
        )
    }

    fun deactivateJoker(
        player: Player,
        jokerId: String
    ): Player {

        return player.copy(
            activeJokers = player.activeJokers - jokerId
        )
    }

    fun getActiveJokers(
        player: Player
    ): List<Joker> {

        return Joker.getAll().filter {
            player.hasJoker(it.id)
        }
    }

    fun applyJokers(
        request: AttackRequest,
        attacker: Player,
        defenderBoard: Board
    ): AttackRequest {

        return interceptors.fold(request) {
                currentRequest, interceptor ->

            interceptor.intercept(
                currentRequest,
                attacker,
                defenderBoard
            )
        }
    }
}