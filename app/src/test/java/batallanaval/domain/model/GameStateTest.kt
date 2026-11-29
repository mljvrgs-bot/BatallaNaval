package batallanaval.domain.model

import com.caos.batallanaval.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class GameStateTest {

    private fun createGame(): GameState {

        val player = Player(
            id = "player_1",
            name = "Jugador 1",
            tokens = TurnToken.initialInventory()
        )

        val cpu = Player(
            id = "cpu",
            name = "CPU",
            isCpu = true,
            tokens = TurnToken.initialInventory()
        )

        return GameState(
            gameId = "game_1",
            mode = GameMode.LOCAL,
            players = mapOf(
                player.id to player,
                cpu.id to cpu
            ),
            boards = mapOf(
                player.id to Board(),
                cpu.id to Board()
            ),
            currentTurnPlayerId = player.id,
            phase = GamePhase.BATTLE,
            selectedMechanics = listOf(
                SpecialMechanicType.NEW_LIFE,
                SpecialMechanicType.RADAR,
                SpecialMechanicType.REPAIR
            )
        )
    }

    private fun createRecovery(): PendingRecovery {
        return PendingRecovery(
            playerId = "player_1",
            opponentId = "cpu",
            ship = Ship(
                id = "ship_1",
                type = ShipType.DESTROYS,
                positions = listOf(
                    Coordinate(0, 0),
                    Coordinate(0, 1)
                ),
                hits = mutableSetOf(
                    Coordinate(0, 0),
                    Coordinate(0, 1)
                )
            )
        )
    }

    @Test
    fun gameContainsTwoPlayers() {
        assertEquals(2, createGame().playerCount)
    }

    @Test
    fun localGameModeIsDetected() {
        assertTrue(createGame().isLocal)
    }

    @Test
    fun onlineGameModeIsDetected() {
        val game = createGame().copy(
            mode = GameMode.ONLINE
        )

        assertFalse(game.isLocal)
    }

    @Test
    fun playerCanBeRetrieved() {
        val game = createGame()

        assertEquals(
            "Jugador 1",
            game.getPlayer("player_1")?.name
        )
    }

    @Test
    fun opponentCanBeRetrieved() {
        val game = createGame()

        assertEquals(
            "cpu",
            game.getOpponentId("player_1")
        )

        assertTrue(
            game.getOpponent("player_1")?.isCpu == true
        )
    }

    @Test
    fun unknownPlayerHasNoOpponent() {
        assertNull(
            createGame().getOpponentId("unknown")
        )
    }

    @Test
    fun boardCanBeRetrieved() {
        assertNotNull(
            createGame().getBoard("player_1")
        )
    }

    @Test
    fun opponentBoardCanBeRetrieved() {
        assertNotNull(
            createGame().getOpponentBoard("player_1")
        )
    }

    @Test
    fun currentPlayerIsDetected() {
        assertEquals(
            "player_1",
            createGame().getCurrentPlayer()?.id
        )
    }

    @Test
    fun currentTurnIsValidated() {
        val game = createGame()

        assertTrue(game.isTurnOf("player_1"))
        assertFalse(game.isTurnOf("cpu"))
    }

    @Test
    fun attacksAreNotAllowedDuringPlacement() {
        val game = createGame().copy(
            phase = GamePhase.PLACEMENT
        )

        assertFalse(game.isTurnOf("player_1"))
    }

    @Test
    fun finishedGameIsDetected() {
        val game = createGame().copy(
            phase = GamePhase.FINISHED,
            winnerId = "player_1",
            currentTurnPlayerId = null
        )

        assertTrue(game.isGameOver)
    }

    @Test
    fun selectedMechanicIsDetected() {
        assertTrue(
            createGame().hasMechanic(
                SpecialMechanicType.NEW_LIFE
            )
        )
    }

    @Test
    fun unavailableMechanicIsRejected() {
        assertFalse(
            createGame().canUseMechanic(
                "player_1",
                SpecialMechanicType.DOUBLE_TURN
            )
        )
    }

    @Test
    fun selectedMechanicCanBeUsed() {
        assertTrue(
            createGame().canUseMechanic(
                "player_1",
                SpecialMechanicType.NEW_LIFE
            )
        )
    }

    @Test
    fun usedMechanicCannotBeUsedAgain() {

        val game = createGame()

        val player = game.getPlayer("player_1")!!
            .copy(
                usedMechanics = setOf(
                    SpecialMechanicType.NEW_LIFE
                )
            )

        val updatedGame = game.updatePlayer(player)

        assertFalse(
            updatedGame.canUseMechanic(
                "player_1",
                SpecialMechanicType.NEW_LIFE
            )
        )

        assertTrue(
            updatedGame.canUseMechanic(
                "cpu",
                SpecialMechanicType.NEW_LIFE
            )
        )
    }

    @Test
    fun updatingPlayerPreservesOriginalState() {

        val game = createGame()

        val player = game.getPlayer("player_1")!!
            .copy(isReady = true)

        val updatedGame = game.updatePlayer(player)

        assertFalse(
            game.getPlayer("player_1")!!.isReady
        )

        assertTrue(
            updatedGame.getPlayer("player_1")!!.isReady
        )
    }

    @Test
    fun updatingBoardPreservesOriginalState() {

        val game = createGame()

        val updatedBoard = Board(size = 5)

        val updatedGame = game.updateBoard(
            "player_1",
            updatedBoard
        )

        assertEquals(
            10,
            game.getBoard("player_1")?.size
        )

        assertEquals(
            5,
            updatedGame.getBoard("player_1")?.size
        )
    }

    @Test
    fun incompleteFleetsAreNotReady() {
        assertFalse(createGame().allPlayersReady)
    }

    @Test
    fun revisionCanBeIncremented() {

        val game = createGame()
        val updatedGame = game.nextRevision()

        assertEquals(0L, game.revision)
        assertEquals(1L, updatedGame.revision)
    }

    @Test
    fun pendingRecoveryStartsInactive() {

        val recovery = createRecovery()

        assertFalse(recovery.isActivated)
        assertFalse(recovery.isComplete)
    }

    @Test
    fun pendingRecoveryCanBeActivated() {

        val recovery = createRecovery().activate()

        assertTrue(recovery.isActivated)
        assertFalse(recovery.isComplete)
    }

    @Test
    fun recoveryRequiresBothPlacements() {

        val recovery = createRecovery()
            .activate()
            .confirmRecoveredShipPlacement()

        assertFalse(recovery.isComplete)

        val completed = recovery
            .confirmOpponentPlacement()

        assertTrue(completed.isComplete)
    }

    @Test
    fun attackActionContainsRequiredData() {

        val action = GameAction.Attack(
            playerId = "player_1",
            tokenId = TurnToken.BasicAttack.id,
            target = Coordinate(5, 5)
        )

        assertEquals("player_1", action.playerId)
        assertEquals("basic_attack", action.tokenId)
        assertEquals(Coordinate(5, 5), action.target)
    }

    @Test
    fun successfulActionContainsEvents() {

        val game = createGame().nextRevision()

        val result = GameActionResult.Success(
            state = game,
            events = listOf(
                GameEvent(
                    type = GameEventType.SHIP_HIT,
                    playerId = "player_1"
                )
            )
        )

        assertTrue(result.isSuccessful)
        assertEquals(1, result.events.size)
        assertEquals(1L, result.state.revision)
    }

    @Test
    fun failedActionContainsError() {

        val game = createGame()

        val result = GameActionResult.Failure(
            state = game,
            error = GameError.INVALID_TURN
        )

        assertFalse(result.isSuccessful)
        assertEquals(
            GameError.INVALID_TURN,
            result.error
        )
        assertEquals(game, result.state)
    }

    @Test(expected = IllegalArgumentException::class)
    fun duplicateMechanicsAreRejected() {

        createGame().copy(
            selectedMechanics = listOf(
                SpecialMechanicType.NEW_LIFE,
                SpecialMechanicType.NEW_LIFE
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeRevisionIsRejected() {
        createGame().copy(revision = -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidCurrentPlayerIsRejected() {

        createGame().copy(
            currentTurnPlayerId = "unknown"
        )
    }

    @Test
    fun legacyConstructorRemainsCompatible() {

        val game = GameState(
            gameId = "legacy_game",
            isLocal = true,
            isPlayerTurn = true,
            isGameOver = false,
            winnerId = null
        )

        assertTrue(game.isLocal)
        assertTrue(game.isPlayerTurn)
        assertFalse(game.isGameOver)
    }
}