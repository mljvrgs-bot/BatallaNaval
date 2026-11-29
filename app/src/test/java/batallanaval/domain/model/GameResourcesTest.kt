package batallanaval.domain.model

import com.caos.batallanaval.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class GameResourcesTest {

    // TURN TOKENS

    @Test
    fun threeTokenTypesAreAvailable() {
        assertEquals(3, TurnToken.getAll().size)
    }

    @Test
    fun basicAttackTargetsOneCell() {
        val target = Coordinate(5, 5)

        val result = TurnToken.BasicAttack
            .getTargetCoordinates(target)

        assertEquals(listOf(target), result)
    }

    @Test
    fun doubleAttackTargetsTwoCells() {
        val result = TurnToken.DoubleAttack
            .getTargetCoordinates(Coordinate(5, 5))

        assertEquals(
            listOf(
                Coordinate(5, 5),
                Coordinate(5, 6)
            ),
            result
        )
    }

    @Test
    fun crossAttackTargetsFiveCells() {
        val result = TurnToken.CrossAttack
            .getTargetCoordinates(Coordinate(5, 5))

        assertEquals(
            setOf(
                Coordinate(5, 5),
                Coordinate(4, 5),
                Coordinate(6, 5),
                Coordinate(5, 4),
                Coordinate(5, 6)
            ),
            result.toSet()
        )
    }

    @Test
    fun initialTokenInventoryIsCorrect() {
        val inventory = TurnToken.initialInventory()

        assertEquals(4, inventory["basic_attack"])
        assertEquals(2, inventory["double_attack"])
        assertEquals(1, inventory["cross_attack"])
        assertEquals(7, inventory.values.sum())
    }

    @Test
    fun tokenCanBeFoundById() {
        assertEquals(
            TurnToken.BasicAttack,
            TurnToken.fromId("basic_attack")
        )
    }

    @Test
    fun unknownTokenReturnsNull() {
        assertNull(
            TurnToken.fromId("unknown")
        )
    }

    @Test
    fun playerCanReceiveInitialInventory() {
        val player = Player(
            id = "player_1",
            name = "Jugador",
            tokens = TurnToken.initialInventory()
        )

        assertTrue(player.hasToken("basic_attack"))
        assertEquals(
            4,
            player.getTokenQuantity("basic_attack")
        )
    }

    // JOKERS

    @Test
    fun threeJokersAreAvailable() {
        assertEquals(3, Joker.getAll().size)
    }

    @Test
    fun jokerIdentifiersAreUnique() {
        val ids = Joker.getAll().map { it.id }

        assertEquals(
            ids.size,
            ids.distinct().size
        )
    }

    @Test
    fun jokerCanBeFoundById() {
        assertEquals(
            Joker.ImprovedArtillery,
            Joker.fromId("improved_artillery")
        )
    }

    @Test
    fun unknownJokerReturnsNull() {
        assertNull(
            Joker.fromId("unknown")
        )
    }

    @Test
    fun playerDetectsActiveJoker() {
        val player = Player(
            id = "player_1",
            name = "Jugador",
            activeJokers = setOf(
                Joker.NavalEconomy.id
            )
        )

        assertTrue(
            player.hasJoker(Joker.NavalEconomy.id)
        )

        assertFalse(
            player.hasJoker(Joker.TacticalReload.id)
        )
    }

    // SPECIAL MECHANICS

    @Test
    fun fiveSpecialMechanicsAreAvailable() {
        assertEquals(
            5,
            SpecialMechanicType.entries.size
        )
    }

    @Test
    fun newMechanicCanBeUsed() {
        val mechanic = SpecialMechanic(
            type = SpecialMechanicType.NEW_LIFE
        )

        assertTrue(mechanic.canBeUsed)
    }

    @Test
    fun usedMechanicCannotBeUsedAgain() {
        val mechanic = SpecialMechanic(
            type = SpecialMechanicType.NEW_LIFE
        ).markAsUsed()

        assertTrue(mechanic.isUsed)
        assertFalse(mechanic.isAvailable)
        assertFalse(mechanic.canBeUsed)
    }

    @Test
    fun disabledMechanicCannotBeUsed() {
        val mechanic = SpecialMechanic(
            type = SpecialMechanicType.RADAR
        ).disable()

        assertFalse(mechanic.canBeUsed)
    }

    @Test
    fun resetRestoresMechanicAvailability() {
        val mechanic = SpecialMechanic(
            type = SpecialMechanicType.REPAIR
        ).markAsUsed().reset()

        assertTrue(mechanic.isAvailable)
        assertFalse(mechanic.isUsed)
        assertTrue(mechanic.canBeUsed)
    }

    @Test
    fun usingMechanicDoesNotModifyOriginal() {
        val original = SpecialMechanic(
            type = SpecialMechanicType.NEW_LIFE
        )

        val updated = original.markAsUsed()

        assertTrue(original.canBeUsed)
        assertFalse(updated.canBeUsed)
    }

    @Test
    fun playerTracksUsedMechanics() {
        val player = Player(
            id = "player_1",
            name = "Jugador",
            usedMechanics = setOf(
                SpecialMechanicType.NEW_LIFE
            )
        )

        assertTrue(
            player.hasUsedMechanic(
                SpecialMechanicType.NEW_LIFE
            )
        )

        assertFalse(
            player.hasUsedMechanic(
                SpecialMechanicType.RADAR
            )
        )
    }
}