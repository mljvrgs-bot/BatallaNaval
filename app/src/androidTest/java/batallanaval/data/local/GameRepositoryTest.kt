package batallanaval.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.caos.batallanaval.data.local.database.AppDatabase
import com.caos.batallanaval.data.repository.GameRepositoryImpl
import com.caos.batallanaval.domain.engine.GameEngine
import com.caos.batallanaval.domain.model.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: GameRepositoryImpl
    private val engine = GameEngine()

    @Before fun setup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = GameRepositoryImpl(db.gameStateDao())
    }

    @After fun teardown() { db.close() }

    @Test fun saveAndLoad() = runBlocking {
        val state = engine.createLocalGame("Jugador")
        repository.saveGameState(state)
        assertEquals(state, repository.getGameState(state.gameId))
    }

    @Test fun saveUpdatesExistingGame() = runBlocking {
        val state = engine.createLocalGame("Jugador")
        repository.saveGameState(state)
        val updated = state.nextRevision()
        repository.saveGameState(updated)
        assertEquals(updated, repository.getGameState(state.gameId))
        assertEquals(1, repository.getSavedLocalGames().size)
    }

    @Test fun finishedGamesAreExcludedFromResumeList() = runBlocking {
        val active = engine.createLocalGame("Jugador")
        val finished = engine.createLocalGame("Jugador").copy(
            phase = GamePhase.FINISHED,
            winnerId = GameState.LOCAL_PLAYER_ID
        )
        repository.saveGameState(active)
        repository.saveGameState(finished)
        assertEquals(listOf(active), repository.getSavedLocalGames())
        assertEquals(finished, repository.getGameState(finished.gameId))
    }

    @Test fun deletedGameCannotBeLoaded() = runBlocking {
        val state = engine.createLocalGame("Jugador")
        repository.saveGameState(state)
        repository.deleteGameState(state.gameId)
        assertNull(repository.getGameState(state.gameId))
    }

    @Test fun unknownGameReturnsNull() = runBlocking {
        assertNull(repository.getGameState("unknown"))
    }
}
