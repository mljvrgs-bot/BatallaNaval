package batallanaval.domain.engine

import com.caos.batallanaval.domain.engine.*
import com.caos.batallanaval.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class JokerAssignmentSystemTest {

    private val system = JokerAssignmentSystem(Random(42))

    @Test
    fun playerReceivesOneJoker() {

        val player = Player("p1", "Capitan")

        val updated = system.assign(player)

        assertEquals(1, updated.activeJokers.size)
    }

    @Test
    fun assignedJokerIsValid() {

        val updated = system.assign(
            Player("p1", "Capitan")
        )

        val jokerId = updated.activeJokers.first()

        assertNotNull(Joker.fromId(jokerId))
    }

    @Test
    fun existingJokerIsPreserved() {

        val player = Player(
            id = "p1",
            name = "Capitan",
            activeJokers = setOf(
                Joker.NavalEconomy.id
            )
        )

        assertEquals(player, system.assign(player))
    }

    @Test
    fun assignmentDoesNotModifyOriginalPlayer() {

        val player = Player("p1", "Capitan")

        system.assign(player)

        assertTrue(player.activeJokers.isEmpty())
    }

    @Test
    fun localGameAssignsJokersToBothPlayers() {

        val state = GameEngine()
            .createLocalGame("Capitan")

        assertEquals(2, state.playerCount)

        assertTrue(
            state.players.values.all {
                it.activeJokers.size == 1
            }
        )
    }

    @Test
    fun onlineHostReceivesJoker() {

        val state = GameEngine().createOnlineGame(
            Player("host", "Anfitrion"),
            "game_1"
        )

        assertEquals(
            1,
            state.getPlayer("host")!!.activeJokers.size
        )
    }

    @Test
    fun onlineGuestReceivesJoker() {

        val engine = GameEngine()

        val initial = engine.createOnlineGame(
            Player("host", "Anfitrion"),
            "game_1"
        )

        val result = engine.joinOnlineGame(
            initial,
            Player("guest", "Invitado")
        ) as GameActionResult.Success

        assertEquals(
            1,
            result.state.getPlayer("guest")!!
                .activeJokers.size
        )
    }

    @Test
    fun joiningDoesNotChangeHostJoker() {

        val engine = GameEngine()

        val initial = engine.createOnlineGame(
            Player("host", "Anfitrion"),
            "game_1"
        )

        val result = engine.joinOnlineGame(
            initial,
            Player("guest", "Invitado")
        ) as GameActionResult.Success

        assertEquals(
            initial.getPlayer("host")!!.activeJokers,
            result.state.getPlayer("host")!!.activeJokers
        )
    }
}