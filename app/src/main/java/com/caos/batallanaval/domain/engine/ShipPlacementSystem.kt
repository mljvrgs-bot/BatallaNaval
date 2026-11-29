package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*

class ShipPlacementSystem {

    fun calculateCoordinates(
        start: Coordinate,
        size: Int,
        orientation: Orientation
    ): List<Coordinate> {
        return (0 until size).map { index ->
            when (orientation) {
                Orientation.HORIZONTAL ->
                    start.offset(0, index)

                Orientation.VERTICAL ->
                    start.offset(index, 0)
            }
        }
    }

    fun canPlaceShip(
        board: Board,
        ship: Ship,
        start: Coordinate
    ): Boolean {

        if (board.getAttackedCoordinates().isNotEmpty()) {
            return false
        }

        if (board.ships.any {
                it.id == ship.id || it.type == ship.type
            }) {
            return false
        }

        val coordinates = calculateCoordinates(
            start,
            ship.size,
            ship.orientation
        )

        return coordinates.all {
            board.isValidCoordinate(it) &&
                    board.getCell(it)?.state == CellState.EMPTY &&
                    !board.isOccupied(it)
        }
    }

    fun placeShip(
        board: Board,
        ship: Ship,
        start: Coordinate
    ): Board? {

        if (!canPlaceShip(board, ship, start)) {
            return null
        }

        val coordinates = calculateCoordinates(
            start,
            ship.size,
            ship.orientation
        )

        val placedShip = ship.copy(
            positions = coordinates,
            hits = mutableSetOf()
        )

        val grid = board.grid.toMutableMap()

        coordinates.forEach { coordinate ->
            grid[coordinate] = Cell(
                coordinate = coordinate,
                state = CellState.SHIP,
                shipId = placedShip.id
            )
        }

        return board.copy(
            grid = grid.toMap(),
            ships = board.ships + placedShip
        )
    }

    fun removeShip(
        board: Board,
        shipId: String
    ): Board? {

        if (board.getAttackedCoordinates().isNotEmpty()) {
            return null
        }

        val ship = board.getShipById(shipId)
            ?: return null

        val grid = board.grid.toMutableMap()

        ship.positions.forEach { coordinate ->
            grid[coordinate] = Cell(coordinate)
        }

        return board.copy(
            grid = grid.toMap(),
            ships = board.ships.filterNot {
                it.id == shipId
            }
        )
    }

    fun isPlacementComplete(board: Board): Boolean {

        if (!board.isFleetComplete) {
            return false
        }

        val positions = board.ships.flatMap {
            it.positions
        }

        if (positions.size != positions.distinct().size) {
            return false
        }

        if (board.getAttackedCoordinates().isNotEmpty()) {
            return false
        }

        if (board.grid.values.count {
                it.state == CellState.SHIP
            } != positions.size) {
            return false
        }

        return board.ships.all { ship ->

            val start = when (ship.orientation) {
                Orientation.HORIZONTAL ->
                    ship.positions.minByOrNull { it.col }

                Orientation.VERTICAL ->
                    ship.positions.minByOrNull { it.row }
            }

            if (start == null) {
                false
            } else {
                val expected = calculateCoordinates(
                    start,
                    ship.size,
                    ship.orientation
                )

                expected.toSet() == ship.positions.toSet() &&
                        expected.all { coordinate ->
                            board.isValidCoordinate(coordinate) &&
                                    board.getCell(coordinate)?.state ==
                                    CellState.SHIP &&
                                    board.getCell(coordinate)?.shipId ==
                                    ship.id
                        } &&
                        ship.hits.isEmpty()
            }
        }
    }
}