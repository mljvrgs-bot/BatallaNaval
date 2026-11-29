package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*
import kotlin.random.Random

class JokerAssignmentSystem(
    private val random: Random = Random.Default
) {

    fun assign(player: Player): Player {

        if (player.activeJokers.isNotEmpty()) {
            return player
        }

        val joker = Joker.getAll().random(random)

        return player.copy(
            activeJokers = setOf(joker.id)
        )
    }

    fun assignToPlayers(state: GameState): GameState {

        return state.copy(
            players = state.players.mapValues { (_, player) ->
                assign(player)
            }
        )
    }
}