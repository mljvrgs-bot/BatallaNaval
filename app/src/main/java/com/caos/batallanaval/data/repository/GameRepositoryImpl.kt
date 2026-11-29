package com.caos.batallanaval.data.repository

import com.caos.batallanaval.data.local.dao.GameStateDao
import com.caos.batallanaval.data.local.mapper.GameStateMapper
import com.caos.batallanaval.domain.model.GameState
import com.caos.batallanaval.domain.repository.GameRepository

class GameRepositoryImpl(
    private val dao: GameStateDao,
    private val mapper: GameStateMapper = GameStateMapper()
) : GameRepository {
    override suspend fun saveGameState(state: GameState) {
        dao.saveGame(mapper.toEntity(state))
    }

    override suspend fun getGameState(gameId: String): GameState? =
        dao.getGameById(gameId)?.let(mapper::toDomain)

    override suspend fun getSavedLocalGames(): List<GameState> =
        dao.getSavedLocalGames().mapNotNull(mapper::toDomain)

    override suspend fun deleteGameState(gameId: String) {
        dao.deleteGame(gameId)
    }
}
