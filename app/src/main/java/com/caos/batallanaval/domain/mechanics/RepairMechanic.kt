package com.caos.batallanaval.domain.mechanics

import com.caos.batallanaval.domain.model.*

class RepairMechanic {
    internal fun apply(state: GameState, player: Player, shipId: String?, target: Coordinate?): GameState? {
        val board = state.getBoard(player.id) ?: return null
        val ship = board.getShipById(shipId ?: return null) ?: return null
        val coordinate = target ?: return null
        if (!ship.isPlaced || ship.isSunk || !ship.hasHit(coordinate)) return null
        val cell = board.getCell(coordinate) ?: return null
        if (cell.state != CellState.HIT || cell.shipId != ship.id) return null
        val positions = ship.positions.sortedWith(compareBy<Coordinate> { it.row }.thenBy { it.col })
        val first = positions.first()
        val last = positions.last()
        val dr = if (ship.orientation == Orientation.VERTICAL) 1 else 0
        val dc = if (ship.orientation == Orientation.HORIZONTAL) 1 else 0
        val newPosition = when (coordinate) {
            first -> last.offset(dr, dc)
            last -> first.offset(-dr, -dc)
            else -> return null
        }
        if (!board.isValidCoordinate(newPosition) || board.isOccupied(newPosition) ||
            board.getCell(newPosition)?.state != CellState.EMPTY) return null
        val newPositions = if (coordinate == first) positions.drop(1) + newPosition
            else listOf(newPosition) + positions.dropLast(1)
        val repaired = ship.copy(positions = newPositions, hits = (ship.hits - coordinate).toMutableSet())
        // Preserve the recorded impact even though the ship has moved away.
        val updated = board.copy(
            ships = board.ships.map { if (it.id == ship.id) repaired else it },
            grid = board.grid + mapOf(
                coordinate to cell.copy(shipId = null),
                newPosition to Cell(newPosition, CellState.SHIP, ship.id)
            )
        )
        return state.updateBoard(player.id, updated)
    }
}
