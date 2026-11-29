package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*
import kotlin.random.Random

class TurnSystem(
    private val random: Random = Random.Default
) {

    fun canPlay(
        state: GameState,
        playerId: String
    ): Boolean {

        return state.phase == GamePhase.BATTLE &&
                state.playerCount == 2 &&
                state.isTurnOf(playerId)
    }

    fun selectFirstPlayer(
        state: GameState
    ): String? {

        if (state.playerCount != 2) {
            return null
        }

        return state.players.keys
            .sorted()
            .random(random)
    }

    fun nextTurn(state: GameState): GameState {

        if (state.phase != GamePhase.BATTLE) {
            return state
        }

        val currentPlayerId = state.currentTurnPlayerId
            ?: return state

        val opponentId = state.getOpponentId(
            currentPlayerId
        ) ?: return state

        val extraTurns =
            state.extraTurns[currentPlayerId] ?: 0

        if (extraTurns > 0) {

            val updatedExtraTurns =
                if (extraTurns == 1) {
                    state.extraTurns - currentPlayerId
                } else {
                    state.extraTurns +
                            (currentPlayerId to extraTurns - 1)
                }

            return state.copy(
                extraTurns = updatedExtraTurns
            )
        }

        return state.copy(
            currentTurnPlayerId = opponentId
        )
    }

    fun grantExtraTurn(
        state: GameState,
        playerId: String
    ): GameState {

        if (!canPlay(state, playerId)) {
            return state
        }

        val currentExtraTurns =
            state.extraTurns[playerId] ?: 0

        return state.copy(
            extraTurns = state.extraTurns +
                    (playerId to currentExtraTurns + 1)
        )
    }
}