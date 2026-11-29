package com.caos.batallanaval.domain.mechanics

import com.caos.batallanaval.domain.engine.TokenSystem
import com.caos.batallanaval.domain.model.*

class ReinforcementMechanic(private val tokens: TokenSystem = TokenSystem()) {
    internal fun apply(state: GameState, player: Player): GameState? {
        val basic = TurnToken.BasicAttack.id
        val double = TurnToken.DoubleAttack.id
        if (player.getTokenQuantity(basic) > Int.MAX_VALUE - 2 ||
            player.getTokenQuantity(double) == Int.MAX_VALUE) return null
        val updated = tokens.addTokens(tokens.addTokens(player, basic, 2), double, 1)
        return state.updatePlayer(updated)
    }
}
