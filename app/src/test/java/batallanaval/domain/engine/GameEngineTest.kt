package batallanaval.domain.engine

import com.caos.batallanaval.domain.engine.*
import com.caos.batallanaval.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class GameEngineTest {

    private val engine = GameEngine()
    private val naval = NavalEngine()

    private val playerId = GameState.LOCAL_PLAYER_ID
    private val cpuId = GameState.CPU_PLAYER_ID

    private fun createGame(): GameState {
        return engine.createLocalGame("Jugador")
    }

    private fun success(
        result: GameActionResult
    ): GameActionResult.Success {

        return result as GameActionResult.Success
    }

    private fun failure(
        result: GameActionResult
    ): GameActionResult.Failure {

        return result as GameActionResult.Failure
    }

    private fun placeFleet(
        initial: GameState,
        ownerId: String = playerId
    ): GameState {

        var state = initial

        ShipType.entries.forEachIndexed { index, type ->

            state = success(
                engine.execute(
                    state,
                    GameAction.PlaceShip(
                        playerId = ownerId,
                        shipId = "${ownerId}_ship_$index",
                        shipType = type,
                        coordinate = Coordinate(index, 0),
                        orientation = Orientation.HORIZONTAL
                    )
                )
            ).state
        }

        return state
    }

    private fun createBattle(): GameState {

        val state = placeFleet(createGame())

        return success(
            engine.execute(
                state,
                GameAction.ConfirmPlacement(playerId)
            )
        ).state.copy(
            currentTurnPlayerId = playerId
        )
    }

    @Test
    fun localGameCreatesTwoPlayers() {

        val state = createGame()

        assertEquals(2, state.playerCount)
        assertEquals(GameMode.LOCAL, state.mode)
    }

    @Test
    fun cpuFleetIsPreparedAutomatically() {

        val state = createGame()

        assertTrue(
            state.getPlayer(cpuId)!!.isReady
        )

        assertTrue(
            state.getBoard(cpuId)!!.isFleetComplete
        )
    }

    @Test
    fun localPlayerStartsWithEmptyBoard() {

        val state = createGame()

        assertTrue(
            state.getBoard(playerId)!!.ships.isEmpty()
        )

        assertFalse(
            state.getPlayer(playerId)!!.isReady
        )
    }

    @Test
    fun gameContainsThreeMechanics() {

        val state = createGame()

        assertEquals(
            3,
            state.selectedMechanics.size
        )

        assertEquals(
            3,
            state.selectedMechanics.toSet().size
        )
    }

    @Test
    fun shipPlacementIncrementsRevision() {

        val initial = createGame()

        val result = success(
            engine.execute(
                initial,
                GameAction.PlaceShip(
                    playerId,
                    "ship_1",
                    ShipType.CARRIER,
                    Coordinate(0, 0),
                    Orientation.HORIZONTAL
                )
            )
        )

        assertEquals(
            initial.revision + 1,
            result.state.revision
        )

        assertEquals(
            1,
            result.state.getBoard(playerId)!!.ships.size
        )
    }

    @Test
    fun invalidPlacementPreservesRevision() {

        val initial = createGame()

        val result = failure(
            engine.execute(
                initial,
                GameAction.PlaceShip(
                    playerId,
                    "ship_1",
                    ShipType.CARRIER,
                    Coordinate(9, 9),
                    Orientation.HORIZONTAL
                )
            )
        )

        assertEquals(
            GameError.INVALID_PLACEMENT,
            result.error
        )

        assertEquals(initial, result.state)
    }

    @Test
    fun placedShipCanBeRemoved() {

        val initial = placeFleet(createGame())

        val shipId = initial.getBoard(playerId)!!
            .ships.first().id

        val result = success(
            engine.execute(
                initial,
                GameAction.RemoveShip(
                    playerId,
                    shipId
                )
            )
        )

        assertEquals(
            4,
            result.state.getBoard(playerId)!!.ships.size
        )
    }

    @Test
    fun incompleteFleetCannotStartBattle() {

        val initial = createGame()

        val result = failure(
            engine.execute(
                initial,
                GameAction.ConfirmPlacement(playerId)
            )
        )

        assertEquals(
            GameError.FLEET_INCOMPLETE,
            result.error
        )
    }

    @Test
    fun completeFleetStartsBattle() {

        val state = createBattle()

        assertEquals(
            GamePhase.BATTLE,
            state.phase
        )

        assertTrue(state.allPlayersReady)
    }

    @Test
    fun attacksAreRejectedDuringPlacement() {

        val result = failure(
            engine.execute(
                createGame(),
                GameAction.Attack(
                    playerId,
                    TurnToken.BasicAttack.id,
                    Coordinate(5, 5)
                )
            )
        )

        assertEquals(
            GameError.INVALID_PHASE,
            result.error
        )
    }

    @Test
    fun attackUpdatesBoardAndResources() {

        val battle = createBattle()

        val player = battle.getPlayer(playerId)!!

        val initial = battle.updatePlayer(
            player.copy(activeJokers = emptySet())
        )

        val result = success(
            engine.execute(
                initial,
                GameAction.Attack(
                    playerId,
                    TurnToken.BasicAttack.id,
                    Coordinate(9, 9)
                )
            )
        )

        assertTrue(
            result.state.getBoard(cpuId)!!
                .isAttacked(Coordinate(9, 9))
        )

        assertEquals(
            3,
            result.state.getPlayer(playerId)!!
                .getTokenQuantity(
                    TurnToken.BasicAttack.id
                )
        )

        assertEquals(
            initial.revision + 1,
            result.state.revision
        )
    }

    @Test
    fun cpuCanExecuteItsTurn() {

        val initial = createBattle().copy(
            currentTurnPlayerId = cpuId
        )

        val result = success(
            engine.executeCpuTurn(initial)
        )

        assertTrue(
            result.state.getBoard(playerId)!!
                .getAttackedCoordinates().isNotEmpty()
        )

        assertEquals(
            playerId,
            result.state.currentTurnPlayerId
        )
    }

    @Test
    fun cpuCannotAttackOutsideItsTurn() {

        val result = failure(
            engine.executeCpuTurn(createBattle())
        )

        assertEquals(
            GameError.INVALID_TURN,
            result.error
        )
    }

    @Test
    fun onlineGameWaitsForOpponent() {

        val state = engine.createOnlineGame(
            Player("user_1", "Jugador 1"),
            "online_game"
        )

        assertEquals(
            GamePhase.WAITING,
            state.phase
        )

        assertEquals(1, state.playerCount)
    }

    @Test
    fun onlineOpponentCanJoin() {

        val initial = engine.createOnlineGame(
            Player("user_1", "Jugador 1"),
            "online_game"
        )

        val result = success(
            engine.joinOnlineGame(
                initial,
                Player("user_2", "Jugador 2")
            )
        )

        assertEquals(2, result.state.playerCount)

        assertEquals(
            GamePhase.PLACEMENT,
            result.state.phase
        )

        assertEquals(
            initial.selectedMechanics,
            result.state.selectedMechanics
        )
    }

    @Test
    fun mechanicExecutionIncrementsRevisionOnce() {

        val initial = createBattle().copy(
            selectedMechanics = listOf(
                SpecialMechanicType.REINFORCEMENT
            )
        )

        val result = success(
            engine.execute(
                initial,
                GameAction.ActivateMechanic(
                    playerId,
                    SpecialMechanicType.REINFORCEMENT
                )
            )
        )

        assertEquals(
            initial.revision + 1,
            result.state.revision
        )

        assertTrue(
            result.state.getPlayer(playerId)!!
                .hasUsedMechanic(
                    SpecialMechanicType.REINFORCEMENT
                )
        )
    }

    @Test
    fun unknownPlayerCannotExecuteActions() {

        val result = failure(
            engine.execute(
                createGame(),
                GameAction.ConfirmPlacement("unknown")
            )
        )

        assertEquals(
            GameError.INVALID_PLAYER,
            result.error
        )
    }

    @Test
    fun abandonmentFinishesGame() {

        val result = success(
            engine.execute(
                createBattle(),
                GameAction.AbandonGame(playerId)
            )
        )

        assertEquals(
            GamePhase.FINISHED,
            result.state.phase
        )

        assertEquals(
            cpuId,
            result.state.winnerId
        )
    }

    @Test
    fun finishedGameRejectsNewActions() {

        val state = success(
            engine.execute(
                createBattle(),
                GameAction.AbandonGame(playerId)
            )
        ).state

        val result = failure(
            engine.execute(
                state,
                GameAction.Attack(
                    playerId,
                    TurnToken.BasicAttack.id,
                    Coordinate(0, 0)
                )
            )
        )

        assertEquals(
            GameError.GAME_ALREADY_FINISHED,
            result.error
        )

        assertEquals(state, result.state)
    }

    @Test
    fun cpuCanActivateAndCompleteItsRecovery() {

        var state = createBattle().copy(
            selectedMechanics = listOf(
                SpecialMechanicType.NEW_LIFE
            )
        )

        var board = state.getBoard(cpuId)!!

        val positions = board.ships.flatMap {
            it.positions
        }

        positions.dropLast(1).forEach { coordinate ->

            board = naval.processAttack(
                board,
                coordinate
            ).first
        }

        state = state.updateBoard(cpuId, board)

        state = success(
            engine.execute(
                state,
                GameAction.Attack(
                    playerId,
                    TurnToken.BasicAttack.id,
                    positions.last()
                )
            )
        ).state

        assertEquals(
            GamePhase.NEW_LIFE,
            state.phase
        )

        state = success(
            engine.executeCpuRecovery(state)
        ).state

        assertTrue(
            state.pendingRecovery!!.isActivated
        )

        state = success(
            engine.executeCpuRecovery(state)
        ).state

        assertTrue(
            state.pendingRecovery!!.recoveredShipPlaced
        )

        state = placeFleet(state)

        state = success(
            engine.execute(
                state,
                GameAction.ConfirmPlacement(playerId)
            )
        ).state

        assertEquals(
            GamePhase.BATTLE,
            state.phase
        )

        assertNull(state.pendingRecovery)

        assertEquals(
            1,
            state.getBoard(cpuId)!!.remainingShipsCount
        )

        assertEquals(
            cpuId,
            state.currentTurnPlayerId
        )
    }
}