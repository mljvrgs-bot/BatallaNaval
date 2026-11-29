package com.caos.batallanaval.data.local.dao

import androidx.room.*
import com.caos.batallanaval.data.local.entity.GameStateEntity

@Dao
interface GameStateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveGame(game: GameStateEntity)

    @Query("SELECT * FROM game_state WHERE gameId = :id")
    suspend fun getGameById(id: String): GameStateEntity?

    @Query("SELECT * FROM game_state WHERE isLocal = 1 AND isGameOver = 0 AND stateJson IS NOT NULL ORDER BY gameId")
    suspend fun getSavedLocalGames(): List<GameStateEntity>

    @Query("DELETE FROM game_state WHERE gameId = :id")
    suspend fun deleteGame(id: String)
}
