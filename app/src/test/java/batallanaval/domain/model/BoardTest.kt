package batallanaval.domain.model

import com.caos.batallanaval.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class BoardTest {

    private fun createShip(): Ship {
        return Ship(
            id = "ship_1",
            type = ShipType.DESTROYS,
            positions = listOf(
                Coordinate(0, 0),
                Coordinate(0, 1)
            )
        )
    }

    private fun createBoardWithShip(
        ship: Ship = createShip()
    ): Board {
        val board = Board()
        val updatedGrid = board.grid.toMutableMap()

        ship.positions.forEach { coordinate ->

            val state = when {
                ship.isSunk -> CellState.SUNK_SHIP
                ship.hasHit(coordinate) -> CellState.HIT
                else -> CellState.SHIP
            }

            updatedGrid[coordinate] = Cell(
                coordinate = coordinate,
                state = state,
                shipId = ship.id
            )
        }

        return board.copy(
            grid = updatedGrid,
            ships = listOf(ship)
        )
    }

    @Test
    fun defaultBoardHasTenRowsAndColumns() {
        val board = Board()

        assertEquals(10, board.size)
        assertEquals(100, board.totalCells)
    }

    @Test
    fun customBoardSizeIsSupported() {
        val board = Board(size = 5)

        assertEquals(5, board.size)
        assertEquals(25, board.totalCells)
    }

    @Test
    fun newBoardHasOnlyEmptyCells() {
        val board = Board()

        assertTrue(
            board.grid.values.all {
                it.state == CellState.EMPTY
            }
        )
    }

    @Test
    fun newBoardHasNoShips() {
        val board = Board()

        assertTrue(board.ships.isEmpty())
        assertEquals(0, board.remainingShipsCount)
    }

    @Test
    fun validCoordinateIsDetected() {
        val board = Board()

        assertTrue(
            board.isValidCoordinate(Coordinate(9, 9))
        )
    }

    @Test
    fun invalidCoordinateIsRejected() {
        val board = Board()

        assertFalse(
            board.isValidCoordinate(Coordinate(10, 10))
        )

        assertFalse(
            board.isValidCoordinate(Coordinate(-1, 0))
        )
    }

    @Test
    fun cellCanBeRetrieved() {
        val board = Board()
        val coordinate = Coordinate(4, 5)

        val cell = board.getCell(coordinate)

        assertNotNull(cell)
        assertEquals(coordinate, cell?.coordinate)
        assertEquals(CellState.EMPTY, cell?.state)
    }

    @Test
    fun invalidCellReturnsNull() {
        val board = Board()

        assertNull(
            board.getCell(Coordinate(10, 10))
        )
    }

    @Test
    fun shipCanBeFoundById() {
        val board = createBoardWithShip()

        val ship = board.getShipById("ship_1")

        assertNotNull(ship)
        assertEquals("ship_1", ship?.id)
    }

    @Test
    fun shipCanBeFoundByCoordinate() {
        val board = createBoardWithShip()

        assertNotNull(
            board.getShipAt(Coordinate(0, 0))
        )

        assertNull(
            board.getShipAt(Coordinate(9, 9))
        )
    }

    @Test
    fun occupiedCoordinatesAreDetected() {
        val board = createBoardWithShip()

        assertTrue(
            board.isOccupied(Coordinate(0, 1))
        )

        assertFalse(
            board.isOccupied(Coordinate(5, 5))
        )
    }

    @Test
    fun emptyCellCanBeAttacked() {
        val board = Board()

        assertTrue(
            board.canAttack(Coordinate(5, 5))
        )
    }

    @Test
    fun shipCellCanBeAttacked() {
        val board = createBoardWithShip()

        assertTrue(
            board.canAttack(Coordinate(0, 0))
        )
    }

    @Test
    fun previouslyAttackedCellIsRejected() {
        val board = createBoardWithShip(
            createShip().receiveHit(Coordinate(0, 0))
        )

        assertTrue(
            board.isAttacked(Coordinate(0, 0))
        )

        assertFalse(
            board.canAttack(Coordinate(0, 0))
        )
    }

    @Test
    fun newBoardHasOneHundredAvailableAttacks() {
        val board = Board()

        assertEquals(
            100,
            board.getAvailableAttackCoordinates().size
        )
    }

    @Test
    fun attackedCoordinatesAreRecorded() {
        val board = createBoardWithShip(
            createShip().receiveHit(Coordinate(0, 0))
        )

        assertEquals(
            listOf(Coordinate(0, 0)),
            board.getAttackedCoordinates()
        )

        assertEquals(
            99,
            board.getAvailableAttackCoordinates().size
        )
    }

    @Test
    fun remainingShipsAreCounted() {
        val board = createBoardWithShip()

        assertEquals(1, board.remainingShipsCount)
        assertEquals(0, board.sunkShipsCount)
        assertEquals(1, board.getRemainingShips().size)
    }

    @Test
    fun sunkShipsAreCounted() {
        val ship = createShip()
            .receiveHit(Coordinate(0, 0))
            .receiveHit(Coordinate(0, 1))

        val board = createBoardWithShip(ship)

        assertEquals(0, board.remainingShipsCount)
        assertEquals(1, board.sunkShipsCount)
        assertEquals(1, board.getSunkShips().size)
        assertTrue(board.allShipsSunk)
    }

    @Test
    fun emptyBoardIsNotDefeated() {
        val board = Board()

        assertFalse(board.allShipsSunk)
    }

    @Test
    fun incompleteFleetIsDetected() {
        val board = createBoardWithShip()

        assertFalse(board.isFleetComplete)
    }

    @Test
    fun completeFleetIsDetected() {
        val initialBoard = Board()

        val ships = ShipType.entries.mapIndexed {
                index, type ->

            Ship(
                id = "ship_$index",
                type = type,
                positions = (0 until type.size).map {
                        col -> Coordinate(index, col)
                }
            )
        }

        val grid = initialBoard.grid.toMutableMap()

        ships.forEach { ship ->
            ship.positions.forEach { coordinate ->
                grid[coordinate] = Cell(
                    coordinate = coordinate,
                    state = CellState.SHIP,
                    shipId = ship.id
                )
            }
        }

        val board = initialBoard.copy(
            grid = grid,
            ships = ships
        )

        assertTrue(board.isFleetComplete)
        assertEquals(5, board.remainingShipsCount)
    }

    @Test
    fun resetClearsBoard() {
        val board = createBoardWithShip()
        val resetBoard = board.reset()

        assertTrue(resetBoard.ships.isEmpty())
        assertEquals(100, resetBoard.totalCells)

        assertTrue(
            resetBoard.grid.values.all {
                it.state == CellState.EMPTY
            }
        )

        assertEquals(1, board.ships.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidBoardSizeIsRejected() {
        Board(size = 0)
    }
}