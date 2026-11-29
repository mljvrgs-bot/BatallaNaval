package com.caos.batallanaval.domain.mechanics

import com.caos.batallanaval.domain.model.*

class RepairMechanic {
    internal fun apply(state: GameState, player: Player, shipId: String?, target: Coordinate?): GameState? {
        val board = state.getBoard(player.id) ?: return null
        val ship = board.getShipById(shipId ?: return null) ?: return null
        val coordinate = target ?: return null
        if (ship.isSunk || !ship.hasHit(coordinate) || !ship.occupies(coordinate)) return null
        val cell = board.getCell(coordinate) ?: return null
        if (cell.state != CellState.HIT || cell.shipId != ship.id) return null
        val repaired = ship.repairHit(coordinate)
        // A repaired cell becomes attackable again; this is a proposed exception.
        val updated = board.copy(
            ships = board.ships.map { if (it.id == ship.id) repaired else it },
            grid = board.grid + (coordinate to cell.copy(state = CellState.SHIP))
        )
        return state.updateBoard(player.id, updated)
    }
}
