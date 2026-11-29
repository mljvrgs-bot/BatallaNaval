package batallanaval.domain.model

import com.caos.batallanaval.domain.model.Coordinate
import com.caos.batallanaval.domain.model.Ship
import com.caos.batallanaval.domain.model.ShipType
import org.junit.Assert.*
import org.junit.Test

class ShipTest {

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

    @Test
    fun fleetOccupiesSeventeenCells() {
        val total = ShipType.entries.sumOf { it.size }

        assertEquals(5, ShipType.entries.size)
        assertEquals(17, total)
    }

    @Test
    fun newShipHasFullHealth() {
        val ship = createShip()

        assertEquals(2, ship.remainingHealth)
        assertFalse(ship.isDamaged)
        assertFalse(ship.isSunk)
    }

    @Test
    fun shipPlacementIsDetected() {
        val ship = createShip()

        assertTrue(ship.isPlaced)
    }

    @Test
    fun unplacedShipIsNotSunk() {
        val ship = Ship(
            id = "ship_1",
            type = ShipType.CARRIER
        )

        assertFalse(ship.isPlaced)
        assertFalse(ship.isSunk)
    }

    @Test
    fun shipReceivesDamage() {
        val ship = createShip()

        val damagedShip = ship.receiveHit(
            Coordinate(0, 0)
        )

        assertTrue(damagedShip.isDamaged)
        assertEquals(1, damagedShip.remainingHealth)
    }

    @Test
    fun hitDoesNotModifyOriginalShip() {
        val ship = createShip()

        val damagedShip = ship.receiveHit(
            Coordinate(0, 0)
        )

        assertTrue(ship.hits.isEmpty())
        assertEquals(1, damagedShip.hits.size)
    }

    @Test
    fun repeatedHitIsIgnored() {
        val coordinate = Coordinate(0, 0)

        val ship = createShip()
            .receiveHit(coordinate)
            .receiveHit(coordinate)

        assertEquals(1, ship.hits.size)
        assertEquals(1, ship.remainingHealth)
    }

    @Test
    fun invalidHitIsIgnored() {
        val ship = createShip()
            .receiveHit(Coordinate(9, 9))

        assertFalse(ship.isDamaged)
        assertEquals(2, ship.remainingHealth)
    }

    @Test
    fun shipSinksWhenAllPositionsAreHit() {
        val ship = createShip()
            .receiveHit(Coordinate(0, 0))
            .receiveHit(Coordinate(0, 1))

        assertTrue(ship.isSunk)
        assertEquals(0, ship.remainingHealth)
    }

    @Test
    fun damagedShipCanBeRepaired() {
        val coordinate = Coordinate(0, 0)

        val ship = createShip()
            .receiveHit(coordinate)
            .repairHit(coordinate)

        assertFalse(ship.isDamaged)
        assertEquals(2, ship.remainingHealth)
    }

    @Test
    fun sunkShipCannotBeRepairedNormally() {
        val ship = createShip()
            .receiveHit(Coordinate(0, 0))
            .receiveHit(Coordinate(0, 1))
            .repairHit(Coordinate(0, 0))

        assertTrue(ship.isSunk)
    }

    @Test
    fun resetDamageRestoresHealth() {
        val ship = createShip()
            .receiveHit(Coordinate(0, 0))
            .resetDamage()

        assertEquals(2, ship.remainingHealth)
        assertTrue(ship.hits.isEmpty())
    }

    @Test
    fun resetPlacementClearsPositionsAndHits() {
        val ship = createShip()
            .receiveHit(Coordinate(0, 0))
            .resetPlacement()

        assertTrue(ship.positions.isEmpty())
        assertTrue(ship.hits.isEmpty())
        assertFalse(ship.isPlaced)
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyShipIdIsRejected() {
        Ship(
            id = "",
            type = ShipType.CARRIER
        )
    }
}