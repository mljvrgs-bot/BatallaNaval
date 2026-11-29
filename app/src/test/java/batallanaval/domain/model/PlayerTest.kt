package batallanaval.domain.model

import com.caos.batallanaval.domain.model.Player
import com.caos.batallanaval.domain.model.SpecialMechanicType
import org.junit.Assert.*
import org.junit.Test

class PlayerTest {

    @Test
    fun playerIsCreatedCorrectly() {
        val player = Player(
            id = "player_1",
            name = "Jugador 1"
        )

        assertEquals("player_1", player.id)
        assertEquals("Jugador 1", player.name)
        assertFalse(player.isCpu)
        assertFalse(player.isReady)
    }

    @Test
    fun cpuIsCreatedCorrectly() {
        val cpu = Player(
            id = "cpu",
            name = "CPU",
            isCpu = true
        )

        assertTrue(cpu.isCpu)
    }

    @Test
    fun tokenQuantityIsCorrect() {
        val player = Player(
            id = "player_1",
            name = "Jugador 1",
            tokens = mapOf("STANDARD" to 4)
        )

        assertEquals(4, player.getTokenQuantity("STANDARD"))
        assertEquals(0, player.getTokenQuantity("UNKNOWN"))
    }

    @Test
    fun playerHasAvailableToken() {
        val player = Player(
            id = "player_1",
            name = "Jugador 1",
            tokens = mapOf(
                "STANDARD" to 4,
                "DOUBLE" to 0
            )
        )

        assertTrue(player.hasToken("STANDARD"))
        assertFalse(player.hasToken("DOUBLE"))
        assertFalse(player.hasToken("UNKNOWN"))
    }

    @Test
    fun activeJokerIsDetected() {
        val player = Player(
            id = "player_1",
            name = "Jugador 1",
            activeJokers = setOf("IMPROVED_ARTILLERY")
        )

        assertTrue(player.hasJoker("IMPROVED_ARTILLERY"))
        assertFalse(player.hasJoker("UNKNOWN"))
    }

    @Test
    fun usedMechanicIsDetected() {
        val player = Player(
            id = "player_1",
            name = "Jugador 1",
            usedMechanics = setOf(
                SpecialMechanicType.NEW_LIFE
            )
        )

        assertTrue(
            player.hasUsedMechanic(
                SpecialMechanicType.NEW_LIFE
            )
        )
    }

    @Test
    fun copyDoesNotModifyOriginalPlayer() {
        val player = Player(
            id = "player_1",
            name = "Jugador 1"
        )

        val updatedPlayer = player.copy(isReady = true)

        assertFalse(player.isReady)
        assertTrue(updatedPlayer.isReady)
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyIdIsRejected() {
        Player(
            id = "",
            name = "Jugador 1"
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyNameIsRejected() {
        Player(
            id = "player_1",
            name = ""
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeTokenQuantityIsRejected() {
        Player(
            id = "player_1",
            name = "Jugador 1",
            tokens = mapOf("STANDARD" to -1)
        )
    }
}