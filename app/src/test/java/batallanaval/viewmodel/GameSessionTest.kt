package batallanaval.viewmodel

import com.caos.batallanaval.viewmodel.GameSession
import com.caos.batallanaval.domain.model.*
import com.caos.batallanaval.domain.repository.GameRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class GameSessionTest {
    private class FakeRepository : GameRepository {
        val games = mutableMapOf<String, GameState>()
        var failWrites = false
        override suspend fun saveGameState(state: GameState) {
            check(!failWrites)
            games[state.gameId] = state
        }
        override suspend fun getGameState(gameId: String) = games[gameId]
        override suspend fun getSavedLocalGames() = games.values.filter { !it.isGameOver }
        override suspend fun deleteGameState(gameId: String) { games.remove(gameId) }
    }
    @Test fun startPersistsInitialGame() = runBlocking {
        val repo = FakeRepository(); val session = GameSession(repo)
        assertTrue(session.startLocal("Capitan"))
        val state = session.state.value!!
        assertEquals(state, repo.games[state.gameId])
        assertEquals(GamePhase.PLACEMENT, state.phase)
    }
    @Test fun successfulPlacementIsPersisted() = runBlocking {
        val repo = FakeRepository(); val session = GameSession(repo)
        session.startLocal("Capitan")
        assertTrue(session.dispatch(GameAction.PlaceShip(session.playerId, "carrier", ShipType.CARRIER, Coordinate(0,0), Orientation.HORIZONTAL)))
        val state = session.state.value!!
        assertEquals(1, state.getBoard(session.playerId)!!.ships.size)
        assertEquals(state, repo.games[state.gameId])
    }
    @Test fun invalidActionPreservesState() = runBlocking {
        val session = GameSession(FakeRepository()); session.startLocal("Capitan")
        val before = session.state.value
        assertFalse(session.dispatch(GameAction.ConfirmPlacement(session.playerId)))
        assertEquals(GameError.FLEET_INCOMPLETE, session.error.value)
        assertEquals(before, session.state.value)
    }
    @Test fun restoreLoadsSameState() = runBlocking {
        val repo = FakeRepository(); val first = GameSession(repo); first.startLocal("Capitan")
        val second = GameSession(repo)
        assertTrue(second.restore(first.state.value!!.gameId))
        assertEquals(first.state.value, second.state.value)
    }
    @Test fun failedWritePreservesPreviousState() = runBlocking {
        val repo = FakeRepository(); val session = GameSession(repo); session.startLocal("Capitan")
        val before = session.state.value; repo.failWrites = true
        assertFalse(session.dispatch(GameAction.PlaceShip(session.playerId, "carrier", ShipType.CARRIER, Coordinate(0,0), Orientation.HORIZONTAL)))
        assertTrue(session.storageError.value)
        assertEquals(before, session.state.value)
        assertFalse(session.busy.value)
    }
    @Test fun missingSaveDoesNotReplaceSession() = runBlocking {
        val session = GameSession(FakeRepository()); session.startLocal("Capitan")
        val before = session.state.value
        assertFalse(session.restore("missing"))
        assertEquals(before, session.state.value)
    }
}
