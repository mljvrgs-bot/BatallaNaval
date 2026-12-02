package com.caos.batallanaval

import com.caos.batallanaval.domain.engine.AttackResult
import com.caos.batallanaval.domain.engine.NavalEngine
import com.caos.batallanaval.domain.model.Board
import com.caos.batallanaval.domain.model.Coordinate
import com.caos.batallanaval.domain.model.DailyChallenge
import com.caos.batallanaval.domain.model.Orientation
import com.caos.batallanaval.domain.model.Ship
import com.caos.batallanaval.domain.model.ShipType
import com.caos.batallanaval.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavalProtocolUnitTest {

    private val engine = NavalEngine()

    @Test
    fun `validacion de posicionamiento impide solapamiento y desbordamiento`() {
        val smallestType = ShipType.entries.minBy { it.size }
        val coords = (0 until smallestType.size).map { Coordinate(0, it) }

        val placedShip = Ship(
            id = "ship_1",
            type = smallestType,
            orientation = Orientation.HORIZONTAL,
            positions = coords
        )
        val boardWithShip = Board(ships = listOf(placedShip))

        // Solapamiento en (0, 0) debe fallar
        val carrier = Ship(id = "carrier", type = ShipType.CARRIER, orientation = Orientation.VERTICAL)
        assertFalse(engine.validateShipPlacement(boardWithShip, carrier, Coordinate(0, 0)))

        // Fuera de tablero en fila 9 con portaviones vertical debe fallar
        assertFalse(engine.validateShipPlacement(boardWithShip, carrier, Coordinate(9, 5)))

        // Posición libre y dentro de límites debe ser válida
        assertTrue(engine.validateShipPlacement(boardWithShip, carrier, Coordinate(2, 2)))
    }

    @Test
    fun `ataque sobre todas las coordenadas de un barco lo marca como hundido`() {
        val smallestType = ShipType.entries.minBy { it.size }
        val coords = (0 until smallestType.size).map { Coordinate(2, 2 + it) }

        val ship = Ship(
            id = "ship_test",
            type = smallestType,
            orientation = Orientation.HORIZONTAL,
            positions = coords
        )
        var board = Board(ships = listOf(ship))

        // Impactar todas las coordenadas menos la última
        for (i in 0 until coords.size - 1) {
            val (updatedBoard, res) = engine.processAttack(board, coords[i])
            assertTrue(res is AttackResult.Hit)
            assertFalse(ship.isSunk)
            board = updatedBoard
        }

        // Impactar la última coordenada debe hundir el barco
        val (_, finalRes) = engine.processAttack(board, coords.last())
        assertTrue(finalRes is AttackResult.Sunk)
        assertTrue(ship.isSunk)
    }

    @Test
    fun `calculo de efectividad en perfil de usuario`() {
        val emptyProfile = UserProfile(uid = "u1", captainName = "Maria", gamesPlayed = 0, wins = 0)
        assertEquals(0, emptyProfile.winRatePercentage)

        val activeProfile = UserProfile(uid = "u1", captainName = "Maria", gamesPlayed = 4, wins = 3)
        assertEquals(75, activeProfile.winRatePercentage)
    }

    @Test
    fun `evaluacion de cumplimiento en desafios diarios`() {
        val challenge = DailyChallenge(
            id = "play_2",
            title = "Patrulla Activa",
            targetProgress = 2,
            currentProgress = 1
        )
        assertFalse(challenge.isCompleted)

        val completedChallenge = challenge.copy(currentProgress = 2)
        assertTrue(completedChallenge.isCompleted)
    }
}