package com.caos.batallanaval.domain.mechanics

import com.caos.batallanaval.domain.engine.TurnSystem
import com.caos.batallanaval.domain.model.*

class DoubleTurnMechanic(private val turns: TurnSystem = TurnSystem()) {
    internal fun apply(state: GameState, player: Player): GameState? {
        if (!turns.canPlay(state, player.id)) return null
        if ((state.extraTurns[player.id] ?: 0) == Int.MAX_VALUE) return null
        return turns.grantExtraTurn(state, player.id)
    }
}
