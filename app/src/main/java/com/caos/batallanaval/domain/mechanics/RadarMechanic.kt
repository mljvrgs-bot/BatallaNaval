package com.caos.batallanaval.domain.mechanics

import com.caos.batallanaval.domain.model.*

class RadarMechanic {
    internal fun apply(state: GameState, player: Player, target: Coordinate?): GameState? {
        val board = state.getOpponentBoard(player.id) ?: return null
        val center = target ?: return null
        if (!board.isValidCoordinate(center)) return null
        val zone = (center.adjacentNeighbors(board.size) + center).toSet()
        val previous = state.revealedCoordinates[player.id].orEmpty()
        return state.copy(revealedCoordinates = state.revealedCoordinates +
            (player.id to (previous + zone)))
    }
}
