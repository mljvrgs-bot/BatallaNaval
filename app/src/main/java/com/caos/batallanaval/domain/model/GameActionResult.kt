package com.caos.batallanaval.domain.model

enum class GameError {
    INVALID_PLAYER,
    INVALID_PHASE,
    INVALID_TURN,
    INVALID_COORDINATE,
    INVALID_SHIP,
    INVALID_PLACEMENT,
    FLEET_INCOMPLETE,
    PLAYER_ALREADY_READY,
    CELL_ALREADY_ATTACKED,
    INVALID_TOKEN,
    TOKEN_UNAVAILABLE,
    INVALID_MECHANIC,
    MECHANIC_UNAVAILABLE,
    MECHANIC_ALREADY_USED,
    INVALID_MECHANIC_TARGET,
    RECOVERY_NOT_AVAILABLE,
    GAME_ALREADY_FINISHED
}

enum class GameEventType {
    SHIP_PLACED,
    SHIP_REMOVED,
    PLAYER_READY,
    BATTLE_STARTED,
    ATTACK_MISSED,
    SHIP_HIT,
    SHIP_SUNK,
    TOKEN_CONSUMED,
    TOKENS_REPLENISHED,
    JOKER_APPLIED,
    MECHANIC_ACTIVATED,
    NEW_LIFE_AVAILABLE,
    SHIP_RECOVERED,
    BOARD_RESET,
    TURN_CHANGED,
    GAME_FINISHED,
    GAME_ABANDONED
}

data class GameEvent(
    val type: GameEventType,
    val playerId: String,
    val targetPlayerId: String? = null,
    val coordinate: Coordinate? = null,
    val shipId: String? = null,
    val tokenId: String? = null,
    val jokerId: String? = null,
    val mechanic: SpecialMechanicType? = null
)

sealed class GameActionResult {

    abstract val state: GameState

    val isSuccessful: Boolean
        get() = this is Success

    data class Success(
        override val state: GameState,
        val events: List<GameEvent> = emptyList()
    ) : GameActionResult()

    data class Failure(
        override val state: GameState,
        val error: GameError
    ) : GameActionResult()
}