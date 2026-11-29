package batallanaval.domain.model

import com.caos.batallanaval.domain.model.Coordinate
import org.junit.Assert.*
import org.junit.Test

class CoordinateTest {

    @Test
    fun coordinateIsCreatedCorrectly() {
        val coordinate = Coordinate(3, 5)

        assertEquals(3, coordinate.row)
        assertEquals(5, coordinate.col)
    }

    @Test
    fun validCoordinateIsWithinBounds() {
        val coordinate = Coordinate(5, 5)

        assertTrue(coordinate.isWithinBounds())
    }

    @Test
    fun cornerCoordinatesAreValid() {
        assertTrue(Coordinate(0, 0).isWithinBounds())
        assertTrue(Coordinate(0, 9).isWithinBounds())
        assertTrue(Coordinate(9, 0).isWithinBounds())
        assertTrue(Coordinate(9, 9).isWithinBounds())
    }

    @Test
    fun negativeCoordinatesAreInvalid() {
        assertFalse(Coordinate(-1, 0).isWithinBounds())
        assertFalse(Coordinate(0, -1).isWithinBounds())
    }

    @Test
    fun coordinatesOutsideBoardAreInvalid() {
        assertFalse(Coordinate(10, 0).isWithinBounds())
        assertFalse(Coordinate(0, 10).isWithinBounds())
    }

    @Test
    fun customBoardSizeIsSupported() {
        assertTrue(Coordinate(4, 4).isWithinBounds(5))
        assertFalse(Coordinate(5, 5).isWithinBounds(5))
    }

    @Test
    fun offsetCreatesCorrectCoordinate() {
        val coordinate = Coordinate(3, 3)

        val result = coordinate.offset(2, -1)

        assertEquals(Coordinate(5, 2), result)
    }

    @Test
    fun offsetDoesNotModifyOriginalCoordinate() {
        val coordinate = Coordinate(3, 3)

        coordinate.offset(2, 2)

        assertEquals(Coordinate(3, 3), coordinate)
    }

    @Test
    fun centerHasFourOrthogonalNeighbors() {
        val coordinate = Coordinate(5, 5)

        val neighbors = coordinate.orthogonalNeighbors()

        assertEquals(4, neighbors.size)

        assertEquals(
            setOf(
                Coordinate(4, 5),
                Coordinate(6, 5),
                Coordinate(5, 4),
                Coordinate(5, 6)
            ),
            neighbors.toSet()
        )
    }

    @Test
    fun cornerHasTwoOrthogonalNeighbors() {
        val coordinate = Coordinate(0, 0)

        val neighbors = coordinate.orthogonalNeighbors()

        assertEquals(2, neighbors.size)
        assertTrue(neighbors.contains(Coordinate(0, 1)))
        assertTrue(neighbors.contains(Coordinate(1, 0)))
    }

    @Test
    fun centerHasEightAdjacentNeighbors() {
        val coordinate = Coordinate(5, 5)

        val neighbors = coordinate.adjacentNeighbors()

        assertEquals(8, neighbors.size)
        assertFalse(neighbors.contains(coordinate))
    }

    @Test
    fun cornerHasThreeAdjacentNeighbors() {
        val coordinate = Coordinate(0, 0)

        val neighbors = coordinate.adjacentNeighbors()

        assertEquals(
            setOf(
                Coordinate(0, 1),
                Coordinate(1, 0),
                Coordinate(1, 1)
            ),
            neighbors.toSet()
        )
    }

    @Test
    fun orthogonalAdjacencyIsDetected() {
        val coordinate = Coordinate(5, 5)

        assertTrue(
            coordinate.isAdjacentTo(Coordinate(5, 6))
        )

        assertTrue(
            coordinate.isAdjacentTo(Coordinate(4, 5))
        )
    }

    @Test
    fun diagonalIsNotOrthogonallyAdjacent() {
        val coordinate = Coordinate(5, 5)

        assertFalse(
            coordinate.isAdjacentTo(Coordinate(6, 6))
        )
    }

    @Test
    fun sameCoordinateIsNotAdjacent() {
        val coordinate = Coordinate(5, 5)

        assertFalse(
            coordinate.isAdjacentTo(coordinate)
        )
    }
}