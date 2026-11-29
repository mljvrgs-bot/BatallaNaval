package com.caos.batallanaval.domain.model

enum class CellState {
    EMPTY,
    SHIP,
    WATER,
    HIT,
    SUNK_SHIP
}

data class Cell(
    val coordinate: Coordinate,
    val state: CellState = CellState.EMPTY,
    val shipId: String? = null
) {

    val isAttacked: Boolean
        get() = state == CellState.WATER ||
                state == CellState.HIT ||
                state == CellState.SUNK_SHIP

    val hasShip: Boolean
        get() = state == CellState.SHIP ||
                state == CellState.HIT ||
                state == CellState.SUNK_SHIP
}

data class Board(
    val size: Int = 10,
    val grid: Map<Coordinate, Cell> = initialGrid(size),
    val ships: List<Ship> = emptyList()
) {

    init {
        require(size > 0) {
            "Board size must be greater than zero"
        }
    }

    companion object {

        const val DEFAULT_SIZE = 10

        fun initialGrid(size: Int): Map<Coordinate, Cell> {
            require(size > 0) {
                "Board size must be greater than zero"
            }

            val map = mutableMapOf<Coordinate, Cell>()

            for (row in 0 until size) {
                for (col in 0 until size) {
                    val coordinate = Coordinate(row, col)

                    map[coordinate] = Cell(
                        coordinate = coordinate
                    )
                }
            }

            return map.toMap()
        }
    }

    val totalCells: Int
        get() = grid.size

    val remainingShipsCount: Int
        get() = ships.count {
            it.isPlaced && !it.isSunk
        }

    val sunkShipsCount: Int
        get() = ships.count { it.isSunk }

    val allShipsSunk: Boolean
        get() = ships.isNotEmpty() &&
                ships.all { it.isSunk }

    val isFleetComplete: Boolean
        get() = ships.size == ShipType.entries.size &&
                ships.map { it.type }.toSet() ==
                ShipType.entries.toSet() &&
                ships.map { it.id }.distinct().size ==
                ships.size &&
                ships.all { it.isPlaced }

    fun isValidCoordinate(
        coordinate: Coordinate
    ): Boolean {
        return coordinate.isWithinBounds(size)
    }

    fun getCell(coordinate: Coordinate): Cell? {
        return grid[coordinate]
    }

    fun getShipById(shipId: String): Ship? {
        return ships.find { it.id == shipId }
    }

    fun getShipAt(coordinate: Coordinate): Ship? {
        return ships.find {
            it.occupies(coordinate)
        }
    }

    fun isOccupied(coordinate: Coordinate): Boolean {
        return getShipAt(coordinate) != null
    }

    fun isAttacked(coordinate: Coordinate): Boolean {
        return getCell(coordinate)?.isAttacked ?: false
    }

    fun canAttack(coordinate: Coordinate): Boolean {
        val cell = getCell(coordinate) ?: return false

        return isValidCoordinate(coordinate) &&
                !cell.isAttacked
    }

    fun getAvailableAttackCoordinates(): List<Coordinate> {
        return grid.keys.filter { canAttack(it) }
    }

    fun getAttackedCoordinates(): List<Coordinate> {
        return grid.values
            .filter { it.isAttacked }
            .map { it.coordinate }
    }

    fun getRemainingShips(): List<Ship> {
        return ships.filter {
            it.isPlaced && !it.isSunk
        }
    }

    fun getSunkShips(): List<Ship> {
        return ships.filter { it.isSunk }
    }

    fun reset(): Board {
        return Board(size = size)
    }
}