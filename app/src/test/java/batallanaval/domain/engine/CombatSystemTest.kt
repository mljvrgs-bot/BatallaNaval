package batallanaval.domain.engine

import com.caos.batallanaval.domain.engine.*
import com.caos.batallanaval.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class CombatSystemTest {

    private val tokens = TokenSystem()
    private val jokers = JokerSystem()
    private val combat = CombatSystem()
    private val placement = ShipPlacementSystem()
    private val navalEngine = NavalEngine()

    private val basicId = TurnToken.BasicAttack.id
    private val doubleId = TurnToken.DoubleAttack.id
    private val crossId = TurnToken.CrossAttack.id

    private fun createPlayer(): Player {

        return Player(
            id = "player_1",
            name = "Jugador",
            tokens = TurnToken.initialInventory()
        )
    }

    private fun createFleet(): Board {

        var board = Board()

        ShipType.entries.forEachIndexed { index, type ->

            board = placement.placeShip(
                board,
                Ship(
                    id = "ship_$index",
                    type = type
                ),
                Coordinate(index, 0)
            )!!
        }

        return board
    }

    private fun createBattle(
        mechanics: List<SpecialMechanicType> =
            emptyList()
    ): GameState {

        val player = createPlayer().copy(
            isReady = true
        )

        val cpu = Player(
            id = "cpu",
            name = "CPU",
            isCpu = true,
            isReady = true,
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
                player.id to createFleet(),
                cpu.id to createFleet()
            ),
            currentTurnPlayerId = player.id,
            phase = GamePhase.BATTLE,
            selectedMechanics = mechanics
        )
    }

    private fun attack(
        state: GameState,
        tokenId: String = basicId,
        target: Coordinate = Coordinate(8, 8),
        playerId: String = "player_1"
    ): GameActionResult {

        return combat.executeAttack(
            state,
            GameAction.Attack(
                playerId = playerId,
                tokenId = tokenId,
                target = target
            )
        )
    }

    private fun prepareFinalAttack(
        state: GameState
    ): Pair<GameState, Coordinate> {

        var board = state.getBoard("cpu")!!

        val positions = board.ships.flatMap {
            it.positions
        }

        val finalTarget = positions.last()

        positions.dropLast(1).forEach { coordinate ->

            board = navalEngine.processAttack(
                board,
                coordinate
            ).first
        }

        return state.updateBoard("cpu", board) to finalTarget
    }

    // TOKEN SYSTEM

    @Test
    fun tokenCanBeConsumed() {

        val player = createPlayer()

        val updated = tokens.consumeToken(
            player,
            basicId
        )!!

        assertEquals(3, updated.getTokenQuantity(basicId))
        assertEquals(4, player.getTokenQuantity(basicId))
    }

    @Test
    fun unavailableTokenCannotBeConsumed() {

        val player = createPlayer().copy(
            tokens = mapOf(basicId to 0)
        )

        assertNull(
            tokens.consumeToken(player, basicId)
        )
    }

    @Test
    fun unknownTokenCannotBeConsumed() {

        assertNull(
            tokens.consumeToken(
                createPlayer(),
                "unknown"
            )
        )
    }

    @Test
    fun emptyInventoryIsDetected() {

        val player = createPlayer().copy(
            tokens = emptyMap()
        )

        assertTrue(tokens.isInventoryEmpty(player))
    }

    @Test
    fun emptyInventoryCanBeReplenished() {

        val player = createPlayer().copy(
            tokens = emptyMap()
        )

        val updated = tokens.replenishIfEmpty(player)

        assertEquals(
            TurnToken.initialInventory(),
            updated.tokens
        )
    }

    @Test
    fun economyJokerIncreasesBasicTokens() {

        val player = createPlayer().copy(
            activeJokers = setOf(
                Joker.NavalEconomy.id
            )
        )

        val updated = tokens.replenishInventory(player)

        assertEquals(
            5,
            updated.getTokenQuantity(basicId)
        )
    }

    @Test
    fun tacticalReloadIncreasesDoubleTokens() {

        val player = createPlayer().copy(
            activeJokers = setOf(
                Joker.TacticalReload.id
            )
        )

        val updated = tokens.replenishInventory(player)

        assertEquals(
            3,
            updated.getTokenQuantity(doubleId)
        )
    }

    @Test
    fun extraTokensCanBeGranted() {

        val player = tokens.addTokens(
            createPlayer(),
            basicId,
            2
        )

        assertEquals(
            6,
            player.getTokenQuantity(basicId)
        )
    }

    // ATTACK REQUEST AND JOKERS

    @Test
    fun attackRequestFiltersInvalidCoordinates() {

        val request = AttackRequest(
            attackerId = "player_1",
            defenderId = "cpu",
            token = TurnToken.CrossAttack,
            target = Coordinate(0, 0)
        )

        assertEquals(
            3,
            request.getValidCoordinates(Board()).size
        )
    }

    @Test
    fun jokerCanBeActivated() {

        val player = jokers.activateJoker(
            createPlayer(),
            Joker.ImprovedArtillery.id
        )!!

        assertTrue(
            player.hasJoker(
                Joker.ImprovedArtillery.id
            )
        )
    }

    @Test
    fun unknownJokerIsRejected() {

        assertNull(
            jokers.activateJoker(
                createPlayer(),
                "unknown"
            )
        )
    }

    @Test
    fun artilleryAddsExtraCoordinate() {

        val player = createPlayer().copy(
            activeJokers = setOf(
                Joker.ImprovedArtillery.id
            )
        )

        val request = AttackRequest(
            attackerId = player.id,
            defenderId = "cpu",
            token = TurnToken.BasicAttack,
            target = Coordinate(5, 5)
        )

        val updated = jokers.applyJokers(
            request,
            player,
            Board()
        )

        assertEquals(2, updated.coordinates.size)

        assertTrue(
            Joker.ImprovedArtillery.id in
                    updated.appliedJokers
        )

        assertEquals(1, request.coordinates.size)
    }

    @Test
    fun artilleryDoesNotModifyDoubleAttack() {

        val player = createPlayer().copy(
            activeJokers = setOf(
                Joker.ImprovedArtillery.id
            )
        )

        val request = AttackRequest(
            attackerId = player.id,
            defenderId = "cpu",
            token = TurnToken.DoubleAttack,
            target = Coordinate(5, 5)
        )

        val updated = jokers.applyJokers(
            request,
            player,
            Board()
        )

        assertEquals(request, updated)
    }

    // COMBAT SYSTEM

    @Test
    fun validAttackConsumesTokenAndChangesTurn() {

        val result = attack(createBattle())
                as GameActionResult.Success

        assertEquals(
            3,
            result.state.getPlayer("player_1")!!
                .getTokenQuantity(basicId)
        )

        assertEquals(
            "cpu",
            result.state.currentTurnPlayerId
        )
    }

    @Test
    fun attackOutsideTurnIsRejected() {

        val state = createBattle()

        val result = attack(
            state,
            playerId = "cpu"
        ) as GameActionResult.Failure

        assertEquals(
            GameError.INVALID_TURN,
            result.error
        )

        assertEquals(state, result.state)
    }

    @Test
    fun attackWithoutTokensIsRejected() {

        var state = createBattle()

        state = state.updatePlayer(
            state.getPlayer("player_1")!!.copy(
                tokens = emptyMap()
            )
        )

        val result = attack(state)
                as GameActionResult.Failure

        assertEquals(
            GameError.TOKEN_UNAVAILABLE,
            result.error
        )

        assertEquals(state, result.state)
    }

    @Test
    fun outOfBoundsAttackPreservesResources() {

        val state = createBattle()

        val result = attack(
            state,
            target = Coordinate(10, 10)
        ) as GameActionResult.Failure

        assertEquals(
            GameError.INVALID_COORDINATE,
            result.error
        )

        assertEquals(state, result.state)
    }

    @Test
    fun repeatedAttackDoesNotConsumeToken() {

        val first = attack(createBattle())
                as GameActionResult.Success

        val state = first.state.copy(
            currentTurnPlayerId = "player_1"
        )

        val result = attack(state)
                as GameActionResult.Failure

        assertEquals(
            GameError.CELL_ALREADY_ATTACKED,
            result.error
        )

        assertEquals(state, result.state)
    }

    @Test
    fun doubleAttackConsumesOnlyOneToken() {

        val result = attack(
            createBattle(),
            tokenId = doubleId,
            target = Coordinate(8, 8)
        ) as GameActionResult.Success

        val board = result.state.getBoard("cpu")!!

        assertTrue(board.isAttacked(Coordinate(8, 8)))
        assertTrue(board.isAttacked(Coordinate(8, 9)))

        assertEquals(
            1,
            result.state.getPlayer("player_1")!!
                .getTokenQuantity(doubleId)
        )
    }

    @Test
    fun crossAttackTargetsFiveCells() {

        val result = attack(
            createBattle(),
            tokenId = crossId,
            target = Coordinate(7, 7)
        ) as GameActionResult.Success

        assertEquals(
            5,
            result.state.getBoard("cpu")!!
                .getAttackedCoordinates().size
        )
    }

    @Test
    fun crossAttackAtCornerTargetsThreeCells() {

        val result = attack(
            createBattle(),
            tokenId = crossId,
            target = Coordinate(9, 9)
        ) as GameActionResult.Success

        assertEquals(
            3,
            result.state.getBoard("cpu")!!
                .getAttackedCoordinates().size
        )
    }

    @Test
    fun artilleryGeneratesJokerEvent() {

        var state = createBattle()

        state = state.updatePlayer(
            state.getPlayer("player_1")!!.copy(
                activeJokers = setOf(
                    Joker.ImprovedArtillery.id
                )
            )
        )

        val result = attack(state)
                as GameActionResult.Success

        assertEquals(
            2,
            result.state.getBoard("cpu")!!
                .getAttackedCoordinates().size
        )

        assertTrue(
            result.events.any {
                it.type == GameEventType.JOKER_APPLIED
            }
        )
    }

    @Test
    fun inventoryIsReplenishedAfterLastToken() {

        var state = createBattle()

        state = state.updatePlayer(
            state.getPlayer("player_1")!!.copy(
                tokens = mapOf(basicId to 1)
            )
        )

        val result = attack(state)
                as GameActionResult.Success

        assertEquals(
            TurnToken.initialInventory(),
            result.state.getPlayer("player_1")!!.tokens
        )

        assertTrue(
            result.events.any {
                it.type == GameEventType.TOKENS_REPLENISHED
            }
        )
    }

    @Test
    fun finalAttackDeclaresWinner() {

        val (state, target) = prepareFinalAttack(
            createBattle()
        )

        val result = attack(
            state,
            target = target
        ) as GameActionResult.Success

        assertEquals(
            GamePhase.FINISHED,
            result.state.phase
        )

        assertEquals(
            "player_1",
            result.state.winnerId
        )
    }

    @Test
    fun newLifePreventsImmediateDefeat() {

        val (state, target) = prepareFinalAttack(
            createBattle(
                mechanics = listOf(
                    SpecialMechanicType.NEW_LIFE
                )
            )
        )

        val result = attack(
            state,
            target = target
        ) as GameActionResult.Success

        assertEquals(
            GamePhase.NEW_LIFE,
            result.state.phase
        )

        assertNotNull(result.state.pendingRecovery)
        assertNull(result.state.winnerId)

        assertEquals(
            "cpu",
            result.state.pendingRecovery?.playerId
        )
    }

    @Test
    fun usedNewLifeCannotPreventDefeatAgain() {

        var state = createBattle(
            mechanics = listOf(
                SpecialMechanicType.NEW_LIFE
            )
        )

        state = state.updatePlayer(
            state.getPlayer("cpu")!!.copy(
                usedMechanics = setOf(
                    SpecialMechanicType.NEW_LIFE
                )
            )
        )

        val (preparedState, target) =
            prepareFinalAttack(state)

        val result = attack(
            preparedState,
            target = target
        ) as GameActionResult.Success

        assertEquals(
            GamePhase.FINISHED,
            result.state.phase
        )

        assertEquals("player_1", result.state.winnerId)
    }

    @Test
    fun attackPreservesOriginalState() {

        val original = createBattle()

        val result = attack(
            original,
            target = Coordinate(0, 0)
        ) as GameActionResult.Success

        assertTrue(
            original.getBoard("cpu")!!
                .getAttackedCoordinates().isEmpty()
        )

        assertTrue(
            original.getBoard("cpu")!!
                .ships.all { it.hits.isEmpty() }
        )

        assertEquals(
            4,
            original.getPlayer("player_1")!!
                .getTokenQuantity(basicId)
        )

        assertEquals(
            1,
            result.state.getBoard("cpu")!!
                .getAttackedCoordinates().size
        )
    }
}