package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*

sealed class AttackResult {

    data class Water(
        val coordinate: Coordinate
    ) : AttackResult()

    data class Hit(
        val coordinate: Coordinate,
        val shipId: String
    ) : AttackResult()

    data class Sunk(
        val coordinate: Coordinate,
        val ship: Ship
    ) : AttackResult()

    data class Invalid(
        val reason: String
    ) : AttackResult()
}

class NavalEngine(
    private val placementSystem: ShipPlacementSystem =
        ShipPlacementSystem()
) {

    fun calculateCoordinates(
        start: Coordinate,
        size: Int,
        orientation: Orientation
    ): List<Coordinate> {

        return placementSystem.calculateCoordinates(
            start,
            size,
            orientation
        )
    }

    fun validateShipPlacement(
        board: Board,
        ship: Ship,
        start: Coordinate
    ): Boolean {

        return placementSystem.canPlaceShip(
            board,
            ship,
            start
        )
    }

    fun processAttack(
        targetBoard: Board,
        targetCoord: Coordinate
    ): Pair<Board, AttackResult> {

        if (!targetBoard.isValidCoordinate(targetCoord)) {
            return targetBoard to AttackResult.Invalid(
                "INVALID_COORDINATE"
            )
        }

        val cell = targetBoard.getCell(targetCoord)
            ?: return targetBoard to AttackResult.Invalid(
                "INVALID_COORDINATE"
            )

        if (cell.isAttacked) {
            return targetBoard to AttackResult.Invalid(
                "CELL_ALREADY_ATTACKED"
            )
        }

        val targetShip = targetBoard.getShipAt(targetCoord)
        val updatedGrid = targetBoard.grid.toMutableMap()

        if (targetShip == null) {

            updatedGrid[targetCoord] = cell.copy(
                state = CellState.WATER,
                shipId = null
            )

            return targetBoard.copy(
                grid = updatedGrid.toMap()
            ) to AttackResult.Water(targetCoord)
        }

        val updatedShip = targetShip.receiveHit(
            targetCoord
        )

        val updatedShips = targetBoard.ships.map { ship ->
            if (ship.id == updatedShip.id) {
                updatedShip
            } else {
                ship
            }
        }

        if (updatedShip.isSunk) {

            updatedShip.positions.forEach { coordinate ->
                updatedGrid[coordinate] = Cell(
                    coordinate = coordinate,
                    state = CellState.SUNK_SHIP,
                    shipId = updatedShip.id
                )
            }

            return targetBoard.copy(
                grid = updatedGrid.toMap(),
                ships = updatedShips
            ) to AttackResult.Sunk(
                coordinate = targetCoord,
                ship = updatedShip
            )
        }

        updatedGrid[targetCoord] = cell.copy(
            state = CellState.HIT,
            shipId = updatedShip.id
        )

        return targetBoard.copy(
            grid = updatedGrid.toMap(),
            ships = updatedShips
        ) to AttackResult.Hit(
            coordinate = targetCoord,
            shipId = updatedShip.id
        )
    }
}