package batallanaval.domain.mechanics

import com.caos.batallanaval.domain.engine.*
import com.caos.batallanaval.domain.mechanics.*
import com.caos.batallanaval.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class MechanicsTest {
    private val manager = MechanicManager(Random(42))
    private val newLife = NewLifeMechanic()
    private val placement = ShipPlacementSystem()
    private val naval = NavalEngine()
    private val combat = CombatSystem()
    private val playerId = "player_1"
    private val cpuId = "cpu"

    private fun fleet(): Board {
        var board = Board()
        ShipType.entries.forEachIndexed { index, type ->
            board = checkNotNull(placement.placeShip(board,
                Ship("ship_$index", type), Coordinate(index, 0)))
        }
        return board
    }

    private fun battle(vararg mechanics: SpecialMechanicType): GameState {
        val player = Player(playerId, "Player", isReady = true,
            tokens = TurnToken.initialInventory())
        val cpu = Player(cpuId, "CPU", isCpu = true, isReady = true,
            tokens = TurnToken.initialInventory())
        return GameState(gameId = "game", mode = GameMode.LOCAL,
            players = mapOf(playerId to player, cpuId to cpu),
            boards = mapOf(playerId to fleet(), cpuId to fleet()),
            currentTurnPlayerId = playerId, phase = GamePhase.BATTLE,
            selectedMechanics = mechanics.toList())
    }

    private fun activate(state: GameState, type: SpecialMechanicType,
                         target: Coordinate? = null, shipId: String? = null,
                         actor: String = playerId): GameActionResult =
        manager.execute(state, GameAction.ActivateMechanic(actor, type, target, shipId))

    private fun success(result: GameActionResult) = result as GameActionResult.Success
    private fun failure(result: GameActionResult) = result as GameActionResult.Failure

    private fun recoveryState(): GameState {
        val state = battle(SpecialMechanicType.NEW_LIFE).copy(currentTurnPlayerId = cpuId)
        var board = state.getBoard(playerId)!!
        val positions = board.ships.flatMap { it.positions }
        positions.dropLast(1).forEach { board = naval.processAttack(board, it).first }
        return success(combat.executeAttack(state.updateBoard(playerId, board),
            GameAction.Attack(cpuId, TurnToken.BasicAttack.id, positions.last()))).state
    }

    private fun activatedRecovery(): GameState = success(activate(recoveryState(),
        SpecialMechanicType.NEW_LIFE)).state

    @Test fun randomSelectionHasThreeUniqueMechanics() {
        repeat(20) {
            val selected = manager.selectMechanics()
            assertEquals(3, selected.size)
            assertEquals(3, selected.toSet().size)
        }
    }

    @Test fun legacySelectionReturnsThreeMechanicObjects() {
        assertEquals(3, manager.getRandomMechanics().size)
    }

    @Test fun unselectedMechanicIsRejected() {
        val state = battle()
        val result = failure(activate(state, SpecialMechanicType.RADAR, Coordinate(0, 0)))
        assertEquals(GameError.MECHANIC_UNAVAILABLE, result.error)
        assertEquals(state, result.state)
    }

    @Test fun wrongTurnIsRejected() {
        val state = battle(SpecialMechanicType.REINFORCEMENT)
        assertEquals(GameError.INVALID_TURN, failure(activate(state,
            SpecialMechanicType.REINFORCEMENT, actor = cpuId)).error)
    }

    @Test fun reinforcementAddsTokensAndPreservesTurn() {
        val original = battle(SpecialMechanicType.REINFORCEMENT)
        val result = success(activate(original, SpecialMechanicType.REINFORCEMENT))
        val player = result.state.getPlayer(playerId)!!
        assertEquals(6, player.getTokenQuantity(TurnToken.BasicAttack.id))
        assertEquals(3, player.getTokenQuantity(TurnToken.DoubleAttack.id))
        assertEquals(playerId, result.state.currentTurnPlayerId)
        assertEquals(4, original.getPlayer(playerId)!!.getTokenQuantity(TurnToken.BasicAttack.id))
        assertTrue(result.events.any { it.type == GameEventType.MECHANIC_ACTIVATED })
    }

    @Test fun mechanicCannotBeUsedTwiceBySamePlayer() {
        val state = success(activate(battle(SpecialMechanicType.REINFORCEMENT),
            SpecialMechanicType.REINFORCEMENT)).state
        assertEquals(GameError.MECHANIC_ALREADY_USED, failure(activate(state,
            SpecialMechanicType.REINFORCEMENT)).error)
    }

    @Test fun mechanicUsageIsIndependentForEachPlayer() {
        val state = success(activate(battle(SpecialMechanicType.REINFORCEMENT),
            SpecialMechanicType.REINFORCEMENT)).state.copy(currentTurnPlayerId = cpuId)
        assertTrue(activate(state, SpecialMechanicType.REINFORCEMENT, actor = cpuId).isSuccessful)
    }

    @Test fun radarRevealsNineCellsWithoutAttacking() {
        val state = battle(SpecialMechanicType.RADAR)
        val result = success(activate(state, SpecialMechanicType.RADAR, Coordinate(5, 5))).state
        assertEquals(9, result.revealedCoordinates[playerId]!!.size)
        assertEquals(state.boards, result.boards)
        assertNull(result.revealedCoordinates[cpuId])
    }

    @Test fun radarAtCornerRevealsFourCells() {
        val state = success(activate(battle(SpecialMechanicType.RADAR),
            SpecialMechanicType.RADAR, Coordinate(0, 0))).state
        assertEquals(4, state.revealedCoordinates[playerId]!!.size)
    }

    @Test fun invalidRadarDoesNotConsumeMechanic() {
        val state = battle(SpecialMechanicType.RADAR)
        val result = failure(activate(state, SpecialMechanicType.RADAR, Coordinate(-1, 0)))
        assertEquals(GameError.INVALID_MECHANIC_TARGET, result.error)
        assertEquals(state, result.state)
    }

    @Test fun repairRestoresHealthWithoutRepeatingAttack() {
        val state = battle(SpecialMechanicType.REPAIR)
        val target = Coordinate(0, 0)
        val board = naval.processAttack(state.getBoard(playerId)!!, target).first
        val result = success(activate(state.updateBoard(playerId, board),
            SpecialMechanicType.REPAIR, target, "ship_0")).state
        val repaired = result.getBoard(playerId)!!
        assertEquals(5, repaired.getShipById("ship_0")!!.remainingHealth)
        assertEquals(CellState.HIT, repaired.getCell(target)!!.state)
        assertFalse(repaired.canAttack(target))
        assertNull(repaired.getCell(target)!!.shipId)
        assertEquals(CellState.SHIP, repaired.getCell(Coordinate(0, 5))!!.state)
        assertTrue(repaired.getShipById("ship_0")!!.occupies(Coordinate(0, 5)))
        assertFalse(repaired.getShipById("ship_0")!!.occupies(target))
        assertEquals(CellState.HIT, board.getCell(target)!!.state)
    }

    @Test fun repairRejectsUndamagedShip() {
        val state = battle(SpecialMechanicType.REPAIR)
        assertEquals(GameError.INVALID_MECHANIC_TARGET, failure(activate(state,
            SpecialMechanicType.REPAIR, Coordinate(0, 0), "ship_0")).error)
    }

    @Test fun doubleTurnGrantsOneExtraAttack() {
        val state = success(activate(battle(SpecialMechanicType.DOUBLE_TURN),
            SpecialMechanicType.DOUBLE_TURN)).state
        val first = success(combat.executeAttack(state,
            GameAction.Attack(playerId, TurnToken.BasicAttack.id, Coordinate(8, 8)))).state
        assertEquals(playerId, first.currentTurnPlayerId)
        val second = success(combat.executeAttack(first,
            GameAction.Attack(playerId, TurnToken.BasicAttack.id, Coordinate(8, 9)))).state
        assertEquals(cpuId, second.currentTurnPlayerId)
    }

    @Test fun newLifeCannotActivateDuringNormalBattle() {
        val state = battle(SpecialMechanicType.NEW_LIFE)
        assertEquals(GameError.RECOVERY_NOT_AVAILABLE,
            failure(activate(state, SpecialMechanicType.NEW_LIFE)).error)
    }

    @Test fun newLifeResetsEnemyBoardAndPreservesPreviouslySunkShips() {
        val before = recoveryState()
        val state = success(activate(before, SpecialMechanicType.NEW_LIFE)).state
        assertEquals(GamePhase.NEW_LIFE, state.phase)
        assertEquals(4, state.getBoard(playerId)!!.sunkShipsCount)
        assertTrue(state.getBoard(cpuId)!!.ships.isEmpty())
        assertFalse(state.getPlayer(cpuId)!!.isReady)
        assertTrue(state.getPlayer(playerId)!!.hasUsedMechanic(SpecialMechanicType.NEW_LIFE))
        assertEquals(5, before.getBoard(playerId)!!.sunkShipsCount)
    }

    @Test fun recoveryRejectsInvalidPosition() {
        val state = activatedRecovery()
        val result = failure(newLife.recoverShip(state,
            GameAction.RecoverShip(playerId, Coordinate(9, 9), Orientation.HORIZONTAL)))
        assertEquals(GameError.INVALID_PLACEMENT, result.error)
        assertEquals(state, result.state)
    }

    @Test fun recoveredShipKeepsOriginalTypeAndSize() {
        val state = activatedRecovery()
        val original = state.pendingRecovery!!.ship
        val result = success(newLife.recoverShip(state,
            GameAction.RecoverShip(playerId, Coordinate(8, 0), Orientation.HORIZONTAL))).state
        val ship = result.getBoard(playerId)!!.getShipById(original.id)!!
        assertEquals(original.type, ship.type)
        assertEquals(original.size, ship.remainingHealth)
        assertEquals(4, result.getBoard(playerId)!!.sunkShipsCount)
        assertEquals(GamePhase.NEW_LIFE, result.phase)
    }

    @Test fun opponentMustPlaceFullFleetBeforeConfirming() {
        val state = activatedRecovery()
        assertEquals(GameError.FLEET_INCOMPLETE,
            failure(newLife.confirmOpponentPlacement(state, cpuId)).error)
    }

    @Test fun gameResumesOnlyAfterBothPlacements() {
        val state = activatedRecovery().updateBoard(cpuId, fleet())
        val confirmed = success(newLife.confirmOpponentPlacement(state, cpuId)).state
        assertEquals(GamePhase.NEW_LIFE, confirmed.phase)
        val resumed = success(newLife.recoverShip(confirmed,
            GameAction.RecoverShip(playerId, Coordinate(8, 0), Orientation.HORIZONTAL))).state
        assertEquals(GamePhase.BATTLE, resumed.phase)
        assertNull(resumed.pendingRecovery)
        assertEquals(playerId, resumed.currentTurnPlayerId)
        assertEquals(1, resumed.getBoard(playerId)!!.remainingShipsCount)
        assertEquals(5, resumed.getBoard(cpuId)!!.remainingShipsCount)
    }

    @Test fun decliningNewLifeFinishesGame() {
        val state = success(newLife.decline(recoveryState(), playerId)).state
        assertEquals(GamePhase.FINISHED, state.phase)
        assertEquals(cpuId, state.winnerId)
    }

    @Test fun repairRejectsMiddleImpact() {
        val state = battle(SpecialMechanicType.REPAIR)
        val target = Coordinate(0, 2)
        val board = naval.processAttack(state.getBoard(playerId)!!, target).first
        val updated = state.updateBoard(playerId, board)
        assertEquals(updated, failure(activate(updated, SpecialMechanicType.REPAIR, target, "ship_0")).state)
    }

    @Test fun repairRejectsPreviouslyAttackedDestination() {
        val state = battle(SpecialMechanicType.REPAIR)
        val target = Coordinate(0, 0)
        var board = naval.processAttack(state.getBoard(playerId)!!, target).first
        board = naval.processAttack(board, Coordinate(0, 5)).first
        val updated = state.updateBoard(playerId, board)
        val result = failure(activate(updated, SpecialMechanicType.REPAIR, target, "ship_0"))
        assertEquals(GameError.INVALID_MECHANIC_TARGET, result.error)
        assertEquals(updated, result.state)
    }

    @Test fun newLifePreservesOldImpactsWhenFreshPlacementExists() {
        val original = recoveryState()
        val last = original.pendingRecovery!!.ship
        val state = success(activate(original, SpecialMechanicType.NEW_LIFE)).state
        val board = state.getBoard(playerId)!!
        assertEquals(original.getBoard(playerId)!!.getAttackedCoordinates().toSet(), board.getAttackedCoordinates().toSet())
        assertTrue(last.positions.all { !board.canAttack(it) })
        val oldStart = last.positions.first()
        assertEquals(GameError.INVALID_PLACEMENT, failure(newLife.recoverShip(state,
            GameAction.RecoverShip(playerId, oldStart, last.orientation))).error)
    }

    @Test fun newLifeCanRecoverWhenNoFreshPlacementExists() {
        val state = recoveryState()
        val pending = state.pendingRecovery!!
        val board = state.getBoard(playerId)!!
        val fullyAttacked = board.copy(grid = board.grid.mapValues { (_, cell) ->
            if (cell.state == CellState.EMPTY) cell.copy(state = CellState.WATER) else cell
        })
        val activated = success(activate(state.updateBoard(playerId, fullyAttacked), SpecialMechanicType.NEW_LIFE)).state
        val recovered = success(newLife.recoverShip(activated, GameAction.RecoverShip(playerId,
            pending.ship.positions.first(), pending.ship.orientation))).state
        val resultBoard = recovered.getBoard(playerId)!!
        assertEquals(1, resultBoard.remainingShipsCount)
        assertEquals(pending.ship.size, resultBoard.getAvailableAttackCoordinates().size)
        assertTrue(resultBoard.getAvailableAttackCoordinates().all { it in pending.ship.positions })
    }
}
