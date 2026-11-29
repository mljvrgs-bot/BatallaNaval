package batallanaval.domain.engine

import com.caos.batallanaval.domain.engine.*
import com.caos.batallanaval.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CpuStrategyTest {

    private val strategy = CpuStrategy(Random(42))
    private val engine = GameEngine()

    private val playerId = GameState.LOCAL_PLAYER_ID
    private val cpuId = GameState.CPU_PLAYER_ID

    private fun createBattle(
        mechanics: List<SpecialMechanicType> = emptyList()
    ): GameState {

        var state = engine.createLocalGame("Jugador")

        ShipType.entries.forEachIndexed { index, type ->

            val result = engine.execute(
                state,
                GameAction.PlaceShip(
                    playerId = playerId,
                    shipId = "ship_$index",
                    shipType = type,
                    coordinate = Coordinate(index, 0),
                    orientation = Orientation.HORIZONTAL
                )
            ) as GameActionResult.Success

            state = result.state
        }

        state = (
                engine.execute(
                    state,
                    GameAction.ConfirmPlacement(playerId)
                ) as GameActionResult.Success
                ).state

        return state.copy(
            currentTurnPlayerId = cpuId,
            selectedMechanics = mechanics
        )
    }

    @Test
    fun cpuCannotUseMechanicsOutsideItsTurn() {

        val state = createBattle(
            listOf(SpecialMechanicType.RADAR)
        ).copy(
            currentTurnPlayerId = playerId
        )

        assertNull(
            strategy.chooseMechanic(state, cpuId)
        )
    }

    @Test
    fun cpuUsesReinforcementWhenTokensAreLow() {

        val state = createBattle(
            listOf(SpecialMechanicType.REINFORCEMENT)
        )

        val cpu = state.getPlayer(cpuId)!!.copy(
            tokens = mapOf(
                TurnToken.BasicAttack.id to 1
            )
        )

        val updated = state.updatePlayer(cpu)

        val action = strategy.chooseMechanic(
            updated,
            cpuId
        )

        assertEquals(
            SpecialMechanicType.REINFORCEMENT,
            action?.mechanic
        )
    }

    @Test
    fun reinforcementIsNotUsedWithFullInventory() {

        val state = createBattle(
            listOf(SpecialMechanicType.REINFORCEMENT)
        )

        assertNull(
            strategy.chooseMechanic(state, cpuId)
        )
    }

    @Test
    fun cpuUsesRadarWhenAvailable() {

        val state = createBattle(
            listOf(SpecialMechanicType.RADAR)
        )

        val action = strategy.chooseMechanic(
            state,
            cpuId
        )

        assertEquals(
            SpecialMechanicType.RADAR,
            action?.mechanic
        )

        assertNotNull(action?.target)
        assertTrue(action!!.target!!.isWithinBounds())
    }

    @Test
    fun cpuDoesNotReuseMechanics() {

        val state = createBattle(
            listOf(SpecialMechanicType.RADAR)
        )

        val cpu = state.getPlayer(cpuId)!!.copy(
            usedMechanics = setOf(
                SpecialMechanicType.RADAR
            )
        )

        assertNull(
            strategy.chooseMechanic(
                state.updatePlayer(cpu),
                cpuId
            )
        )
    }

    @Test
    fun cpuCanChooseDoubleTurn() {

        val state = createBattle(
            listOf(SpecialMechanicType.DOUBLE_TURN)
        )

        val action = strategy.chooseMechanic(
            state,
            cpuId
        )

        assertEquals(
            SpecialMechanicType.DOUBLE_TURN,
            action?.mechanic
        )
    }

    @Test
    fun cpuPrioritizesRevealedShips() {

        val state = createBattle()

        val target = state.getBoard(playerId)!!
            .ships.first().positions.first()

        val revealedState = state.copy(
            revealedCoordinates = mapOf(
                cpuId to setOf(target)
            )
        )

        assertEquals(
            target,
            strategy.chooseAttackTarget(
                revealedState,
                cpuId
            )
        )
    }

    @Test
    fun cpuSearchesAroundPreviousHits() {

        val state = createBattle()
        val naval = NavalEngine()

        val board = state.getBoard(playerId)!!

        val target = board.ships.first()
            .positions.first()

        val attacked = naval.processAttack(
            board,
            target
        ).first

        val updated = state.updateBoard(
            playerId,
            attacked
        )

        val selected = strategy.chooseAttackTarget(
            updated,
            cpuId
        )

        assertNotNull(selected)

        assertTrue(
            selected in target.orthogonalNeighbors()
        )

        assertFalse(
            attacked.isAttacked(selected!!)
        )
    }

    @Test
    fun cpuDoesNotRepeatAttacks() {

        val state = createBattle()
        val naval = NavalEngine()

        val target = Coordinate(9, 9)

        val attacked = naval.processAttack(
            state.getBoard(playerId)!!,
            target
        ).first

        val updated = state.updateBoard(
            playerId,
            attacked
        )

        repeat(100) {

            val selected = strategy.chooseAttackTarget(
                updated,
                cpuId
            )

            assertNotNull(selected)
            assertNotEquals(target, selected)
        }
    }

    @Test
    fun cpuStepExecutesMechanicThroughGameEngine() {

        val initial = createBattle(
            listOf(SpecialMechanicType.DOUBLE_TURN)
        )

        val result = engine.executeCpuStep(initial)
                as GameActionResult.Success

        assertTrue(
            result.state.getPlayer(cpuId)!!
                .hasUsedMechanic(
                    SpecialMechanicType.DOUBLE_TURN
                )
        )

        assertEquals(
            initial.revision + 1,
            result.state.revision
        )

        assertEquals(
            cpuId,
            result.state.currentTurnPlayerId
        )
    }
}