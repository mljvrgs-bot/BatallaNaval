package batallanaval.domain.engine

import com.caos.batallanaval.domain.engine.*
import com.caos.batallanaval.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CoreEngineTest {

    private val placement = ShipPlacementSystem()
    private val engine = NavalEngine()
    private val turns = TurnSystem(Random(42))
    private val cpu = CpuOpponent(random = Random(42))
    private val games = GameStateSystem(
        random = Random(42)
    )

    private fun createShip(
        id: String = "ship_1",
        type: ShipType = ShipType.DESTROYS
    ): Ship {
        return Ship(
            id = id,
            type = type
        )
    }

    private fun createBoardWithShip(): Board {
        return placement.placeShip(
            Board(),
            createShip(),
            Coordinate(0, 0)
        )!!
    }

    private fun createGame(): GameState {
        return games.createGame(
            mode = GameMode.LOCAL,
            player = Player(
                id = "player_1",
                name = "Jugador"
            )
        )
    }

    private fun createBattle(): GameState {

        var state = createGame()

        state = state.updateBoard(
            "player_1",
            cpu.generateCpuBoard()
        )

        state = state.updateBoard(
            "cpu",
            cpu.generateCpuBoard()
        )

        state = games.confirmPlacement(
            state,
            "player_1"
        )!!

        state = games.confirmPlacement(
            state,
            "cpu"
        )!!

        return state.copy(
            currentTurnPlayerId = "player_1"
        )
    }

    // SHIP PLACEMENT SYSTEM

    @Test
    fun horizontalCoordinatesAreCorrect() {

        val coordinates = placement.calculateCoordinates(
            Coordinate(2, 2),
            3,
            Orientation.HORIZONTAL
        )

        assertEquals(
            listOf(
                Coordinate(2, 2),
                Coordinate(2, 3),
                Coordinate(2, 4)
            ),
            coordinates
        )
    }

    @Test
    fun verticalCoordinatesAreCorrect() {

        val coordinates = placement.calculateCoordinates(
            Coordinate(2, 2),
            3,
            Orientation.VERTICAL
        )

        assertEquals(
            listOf(
                Coordinate(2, 2),
                Coordinate(3, 2),
                Coordinate(4, 2)
            ),
            coordinates
        )
    }

    @Test
    fun validShipCanBePlaced() {

        val board = createBoardWithShip()

        assertEquals(1, board.ships.size)

        assertEquals(
            CellState.SHIP,
            board.getCell(Coordinate(0, 0))?.state
        )
    }

    @Test
    fun shipOutsideBoardIsRejected() {

        val result = placement.placeShip(
            Board(),
            createShip(),
            Coordinate(9, 9)
        )

        assertNull(result)
    }

    @Test
    fun overlappingShipIsRejected() {

        val result = placement.placeShip(
            createBoardWithShip(),
            createShip("ship_2", ShipType.CARRIER),
            Coordinate(0, 0)
        )

        assertNull(result)
    }

    @Test
    fun duplicatedShipTypeIsRejected() {

        val result = placement.placeShip(
            createBoardWithShip(),
            createShip("ship_2"),
            Coordinate(5, 5)
        )

        assertNull(result)
    }

    @Test
    fun duplicatedShipIdIsRejected() {

        val result = placement.placeShip(
            createBoardWithShip(),
            createShip("ship_1", ShipType.CARRIER),
            Coordinate(5, 0)
        )

        assertNull(result)
    }

    @Test
    fun shipCanBeRemoved() {

        val original = createBoardWithShip()

        val updated = placement.removeShip(
            original,
            "ship_1"
        )!!

        assertTrue(updated.ships.isEmpty())

        assertEquals(
            CellState.EMPTY,
            updated.getCell(Coordinate(0, 0))?.state
        )

        assertEquals(1, original.ships.size)
    }

    @Test
    fun incompleteFleetIsRejected() {

        assertFalse(
            placement.isPlacementComplete(
                createBoardWithShip()
            )
        )
    }

    @Test
    fun completeFleetIsAccepted() {

        assertTrue(
            placement.isPlacementComplete(
                cpu.generateCpuBoard()
            )
        )
    }

    // NAVAL ENGINE

    @Test
    fun waterAttackIsDetected() {

        val (board, result) = engine.processAttack(
            Board(),
            Coordinate(5, 5)
        )

        assertTrue(result is AttackResult.Water)

        assertEquals(
            CellState.WATER,
            board.getCell(Coordinate(5, 5))?.state
        )
    }

    @Test
    fun shipHitIsDetected() {

        val (board, result) = engine.processAttack(
            createBoardWithShip(),
            Coordinate(0, 0)
        )

        assertTrue(result is AttackResult.Hit)

        assertEquals(
            1,
            board.ships.first().remainingHealth
        )
    }

    @Test
    fun sunkShipIsDetected() {

        val original = createBoardWithShip()

        val firstAttack = engine.processAttack(
            original,
            Coordinate(0, 0)
        ).first

        val (updated, result) = engine.processAttack(
            firstAttack,
            Coordinate(0, 1)
        )

        assertTrue(result is AttackResult.Sunk)
        assertTrue(updated.allShipsSunk)

        assertTrue(
            updated.ships.first().positions.all {
                updated.getCell(it)?.state ==
                        CellState.SUNK_SHIP
            }
        )
    }

    @Test
    fun repeatedAttackIsRejected() {

        val board = engine.processAttack(
            Board(),
            Coordinate(5, 5)
        ).first

        val (updated, result) = engine.processAttack(
            board,
            Coordinate(5, 5)
        )

        assertTrue(result is AttackResult.Invalid)
        assertEquals(board, updated)
    }

    @Test
    fun outOfBoundsAttackIsRejected() {

        val board = Board()

        val (updated, result) = engine.processAttack(
            board,
            Coordinate(10, 10)
        )

        assertTrue(result is AttackResult.Invalid)
        assertEquals(board, updated)
    }

    @Test
    fun attackPreservesOriginalBoard() {

        val original = createBoardWithShip()

        val updated = engine.processAttack(
            original,
            Coordinate(0, 0)
        ).first

        assertTrue(
            original.ships.first().hits.isEmpty()
        )

        assertEquals(
            CellState.SHIP,
            original.getCell(Coordinate(0, 0))?.state
        )

        assertEquals(
            1,
            updated.ships.first().hits.size
        )
    }

    // TURN SYSTEM

    @Test
    fun currentPlayerCanPlay() {

        val state = createBattle()

        assertTrue(
            turns.canPlay(state, "player_1")
        )

        assertFalse(
            turns.canPlay(state, "cpu")
        )
    }

    @Test
    fun turnChangesToOpponent() {

        val updated = turns.nextTurn(createBattle())

        assertEquals(
            "cpu",
            updated.currentTurnPlayerId
        )
    }

    @Test
    fun extraTurnIsConsumed() {

        val state = turns.grantExtraTurn(
            createBattle(),
            "player_1"
        )

        val updated = turns.nextTurn(state)

        assertEquals(
            "player_1",
            updated.currentTurnPlayerId
        )

        assertEquals(
            0,
            updated.extraTurns["player_1"] ?: 0
        )

        assertEquals(
            "cpu",
            turns.nextTurn(updated).currentTurnPlayerId
        )
    }

    @Test
    fun placementPhaseDoesNotAllowTurns() {

        val state = createGame()

        assertFalse(
            turns.canPlay(state, "player_1")
        )

        assertEquals(
            state,
            turns.nextTurn(state)
        )
    }

    // GAME STATE SYSTEM

    @Test
    fun localGameCreatesCpuOpponent() {

        val state = createGame()

        assertEquals(2, state.playerCount)
        assertEquals(GamePhase.PLACEMENT, state.phase)
        assertTrue(state.getPlayer("cpu")!!.isCpu)
        assertEquals(2, state.boards.size)
    }

    @Test
    fun gameSelectsThreeDifferentMechanics() {

        val state = createGame()

        assertEquals(
            3,
            state.selectedMechanics.size
        )

        assertEquals(
            3,
            state.selectedMechanics.distinct().size
        )
    }

    @Test
    fun initialInventoryIsAssignedToBothPlayers() {

        val state = createGame()

        assertTrue(
            state.players.values.all {
                it.tokens == TurnToken.initialInventory()
            }
        )
    }

    @Test
    fun onlineGameWaitsForSecondPlayer() {

        val state = games.createGame(
            GameMode.ONLINE,
            Player("player_1", "Jugador 1")
        )

        assertEquals(GamePhase.WAITING, state.phase)
        assertEquals(1, state.playerCount)
    }

    @Test
    fun secondPlayerCanJoinOnlineGame() {

        val state = games.createGame(
            GameMode.ONLINE,
            Player("player_1", "Jugador 1")
        )

        val updated = games.joinGame(
            state,
            Player("player_2", "Jugador 2")
        )!!

        assertEquals(2, updated.playerCount)
        assertEquals(GamePhase.PLACEMENT, updated.phase)

        assertEquals(
            state.selectedMechanics,
            updated.selectedMechanics
        )

        assertNull(
            games.joinGame(
                updated,
                Player("player_3", "Jugador 3")
            )
        )
    }

    @Test
    fun incompletePlacementCannotBeConfirmed() {

        assertNull(
            games.confirmPlacement(
                createGame(),
                "player_1"
            )
        )
    }

    @Test
    fun battleStartsWhenBothPlayersAreReady() {

        val state = createBattle()

        assertEquals(GamePhase.BATTLE, state.phase)
        assertTrue(state.allPlayersReady)
        assertNotNull(state.currentTurnPlayerId)
    }

    @Test
    fun gameCanBeFinished() {

        val state = games.finishGame(
            createBattle(),
            "player_1"
        )

        assertEquals(GamePhase.FINISHED, state.phase)
        assertEquals("player_1", state.winnerId)
        assertNull(state.currentTurnPlayerId)
    }

    @Test
    fun abandonmentDeclaresOpponentWinner() {

        val state = games.abandonGame(
            createBattle(),
            "player_1"
        )!!

        assertTrue(state.isGameOver)
        assertEquals("cpu", state.winnerId)
    }

    // CPU OPPONENT

    @Test
    fun cpuGeneratesFiveValidShips() {

        repeat(20) {

            val board = cpu.generateCpuBoard()

            assertEquals(5, board.ships.size)

            assertEquals(
                17,
                board.ships.flatMap {
                    it.positions
                }.distinct().size
            )

            assertTrue(
                placement.isPlacementComplete(board)
            )
        }
    }

    @Test
    fun cpuDoesNotRepeatAttackedCoordinates() {

        val attacked = Coordinate(5, 5)

        val board = engine.processAttack(
            Board(),
            attacked
        ).first

        repeat(100) {

            val target = cpu.chooseAttackCoordinate(board)

            assertNotNull(target)
            assertNotEquals(attacked, target)
            assertTrue(board.canAttack(target!!))
        }
    }

    @Test
    fun cpuReturnsNullWhenNoTargetsRemain() {

        val board = Board()

        val attackedBoard = board.copy(
            grid = board.grid.mapValues {
                it.value.copy(state = CellState.WATER)
            }
        )

        assertNull(
            cpu.chooseAttackCoordinate(attackedBoard)
        )
    }

    @Test
    fun cpuCanPrepareItsFleet() {

        val state = cpu.prepareCpu(createGame(), games)

        assertTrue(state.getPlayer("cpu")!!.isReady)

        assertTrue(
            state.getBoard("cpu")!!.isFleetComplete
        )
    }

    @Test
    fun cpuCanGenerateAttackAction() {

        val state = createBattle().copy(
            currentTurnPlayerId = "cpu"
        )

        val action = cpu.createAttackAction(
            state,
            "cpu"
        )

        assertNotNull(action)
        assertEquals("cpu", action?.playerId)

        assertTrue(
            state.getOpponentBoard("cpu")!!
                .canAttack(action!!.target)
        )
    }
}