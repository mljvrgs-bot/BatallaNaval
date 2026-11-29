package batallanaval.data.local

import com.caos.batallanaval.data.local.mapper.GameStateMapper
import com.caos.batallanaval.domain.engine.GameEngine
import com.caos.batallanaval.domain.engine.NavalEngine
import com.caos.batallanaval.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class GameStateMapperTest {
    private val mapper = GameStateMapper()
    private val engine = GameEngine()
    private val playerId = GameState.LOCAL_PLAYER_ID
    private val cpuId = GameState.CPU_PLAYER_ID

    private fun state() = engine.createLocalGame("Jugador")
    private fun roundTrip(state: GameState) = mapper.toDomain(mapper.toEntity(state))!!

    @Test fun initialStateRoundTrips() {
        val original = state()
        assertEquals(original, roundTrip(original))
    }

    @Test fun coordinatesAndHitsRoundTrip() {
        val original = state()
        val board = original.getBoard(cpuId)!!
        val target = board.ships.first().positions.first()
        val attacked = NavalEngine().processAttack(board, target).first
        val updated = original.updateBoard(cpuId, attacked)
        val restored = roundTrip(updated)
        assertEquals(updated, restored)
        assertEquals(CellState.HIT, restored.getBoard(cpuId)!!.getCell(target)!!.state)
        assertTrue(restored.getBoard(cpuId)!!.getShipAt(target)!!.hasHit(target))
    }

    @Test fun resourcesAndMechanicsRoundTrip() {
        var original = state()
        original = original.updatePlayer(original.getPlayer(playerId)!!.copy(
            tokens = mapOf(TurnToken.BasicAttack.id to 2),
            activeJokers = setOf(Joker.NavalEconomy.id),
            usedMechanics = setOf(SpecialMechanicType.RADAR)
        )).copy(
            selectedMechanics = listOf(SpecialMechanicType.RADAR),
            revealedCoordinates = mapOf(playerId to setOf(Coordinate(3, 4))),
            extraTurns = mapOf(playerId to 1),
            revision = 12
        )
        assertEquals(original, roundTrip(original))
    }

    @Test fun pendingRecoveryRoundTrips() {
        val original = state()
        val ship = original.getBoard(cpuId)!!.ships.first()
        val sunk = ship.copy(hits = ship.positions.toMutableSet())
        val updated = original.copy(
            phase = GamePhase.NEW_LIFE,
            selectedMechanics = listOf(SpecialMechanicType.NEW_LIFE),
            pendingRecovery = PendingRecovery(cpuId, playerId, sunk).activate()
        )
        assertEquals(updated, roundTrip(updated))
    }

    @Test fun finishedGameRoundTrips() {
        val original = state().copy(phase = GamePhase.FINISHED, winnerId = playerId)
        assertEquals(original, roundTrip(original))
    }

    @Test fun legacyMetadataIsNotRestoredAsCompleteGame() {
        val entity = mapper.toEntity(state()).copy(stateJson = null)
        assertNull(mapper.toDomain(entity))
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankIdIsRejected() {
        mapper.toEntity(state().copy(gameId = ""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun onlineGameIsRejected() {
        mapper.toEntity(engine.createOnlineGame(Player("user", "Usuario"), "online"))
    }
}
