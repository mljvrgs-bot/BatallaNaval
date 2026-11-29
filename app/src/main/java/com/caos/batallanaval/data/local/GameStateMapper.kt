package com.caos.batallanaval.data.local.mapper

import com.caos.batallanaval.data.local.entity.GameStateEntity
import com.caos.batallanaval.domain.model.GameState
import com.google.gson.GsonBuilder

class GameStateMapper {
    private val gson = GsonBuilder()
        .enableComplexMapKeySerialization()
        .serializeNulls()
        .create()

    fun toEntity(state: GameState): GameStateEntity {
        require(state.gameId.isNotBlank())
        require(state.isLocal) { "Only local games may be saved in Room" }
        return GameStateEntity(
            gameId = state.gameId,
            isLocal = state.isLocal,
            isPlayerTurn = state.isPlayerTurn,
            isGameOver = state.isGameOver,
            winnerId = state.winnerId,
            stateJson = gson.toJson(state)
        )
    }

    fun toDomain(entity: GameStateEntity): GameState? {
        val json = entity.stateJson ?: return null
        val state = requireNotNull(gson.fromJson(json, GameState::class.java))
        require(state.gameId == entity.gameId && state.isLocal && entity.isLocal)
        require(state.isGameOver == entity.isGameOver && state.winnerId == entity.winnerId)
        // Re-run the top-level constructor validations after deserialization.
        return state.copy()
    }
}
