package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*
import java.util.UUID
import kotlin.random.Random

class GameStateSystem(
    private val placementSystem: ShipPlacementSystem =
        ShipPlacementSystem(),
    private val turnSystem: TurnSystem = TurnSystem(),
    private val random: Random = Random.Default
) {

    fun createGame(
        mode: GameMode,
        player: Player,
        opponent: Player? = null,
        gameId: String = UUID.randomUUID().toString()
    ): GameState {

        require(gameId.isNotBlank())
        require(!player.isCpu)

        if (opponent != null) {
            require(player.id != opponent.id)
        }

        val secondPlayer = when (mode) {

            GameMode.LOCAL -> {
                require(opponent == null || opponent.isCpu)

                opponent ?: Player(
                    id = GameState.CPU_PLAYER_ID,
                    name = "CPU",
                    isCpu = true
                )
            }

            GameMode.ONLINE -> {
                require(opponent == null || !opponent.isCpu)
                opponent
            }
        }

        require(secondPlayer?.id != player.id)

        val participants = listOfNotNull(
            player,
            secondPlayer
        ).associate { participant ->

            participant.id to participant.copy(
                isReady = false,
                tokens = TurnToken.initialInventory(),
                activeJokers = emptySet(),
                usedMechanics = emptySet()
            )
        }

        return GameState(
            gameId = gameId,
            mode = mode,
            players = participants,
            boards = participants.keys.associateWith {
                Board()
            },
            phase = if (participants.size == 2) {
                GamePhase.PLACEMENT
            } else {
                GamePhase.WAITING
            },
            selectedMechanics = SpecialMechanicType.entries
                .shuffled(random)
                .take(3)
        )
    }

    fun joinGame(
        state: GameState,
        player: Player
    ): GameState? {

        if (state.mode != GameMode.ONLINE ||
            state.phase != GamePhase.WAITING ||
            state.playerCount != 1 ||
            player.id in state.players ||
            player.isCpu
        ) {
            return null
        }

        val newPlayer = player.copy(
            isReady = false,
            tokens = TurnToken.initialInventory(),
            activeJokers = emptySet(),
            usedMechanics = emptySet()
        )

        return state.copy(
            players = state.players +
                    (newPlayer.id to newPlayer),

            boards = state.boards +
                    (newPlayer.id to Board()),

            phase = GamePhase.PLACEMENT
        )
    }

    fun confirmPlacement(
        state: GameState,
        playerId: String
    ): GameState? {

        if (state.phase != GamePhase.PLACEMENT) {
            return null
        }

        val player = state.getPlayer(playerId)
            ?: return null

        if (player.isReady) {
            return null
        }

        val board = state.getBoard(playerId)
            ?: return null

        if (board.size != Board.DEFAULT_SIZE ||
            !placementSystem.isPlacementComplete(board)
        ) {
            return null
        }

        val updatedState = state.updatePlayer(
            player.copy(isReady = true)
        )

        if (!updatedState.allPlayersReady) {
            return updatedState
        }

        val firstPlayerId = turnSystem.selectFirstPlayer(
            updatedState
        ) ?: return null

        return updatedState.copy(
            phase = GamePhase.BATTLE,
            currentTurnPlayerId = firstPlayerId
        )
    }

    fun isPlayerDefeated(
        state: GameState,
        playerId: String
    ): Boolean {

        return state.getBoard(playerId)
            ?.allShipsSunk == true
    }

    fun finishGame(
        state: GameState,
        winnerId: String
    ): GameState {

        require(winnerId in state.players)

        if (state.isGameOver) {
            return state
        }

        return state.copy(
            phase = GamePhase.FINISHED,
            winnerId = winnerId,
            currentTurnPlayerId = null,
            pendingRecovery = null,
            extraTurns = emptyMap()
        )
    }

    fun abandonGame(
        state: GameState,
        playerId: String
    ): GameState? {

        if (state.isGameOver ||
            playerId !in state.players
        ) {
            return null
        }

        val opponentId = state.getOpponentId(playerId)

        if (opponentId == null) {
            return state.copy(
                phase = GamePhase.FINISHED,
                winnerId = null,
                currentTurnPlayerId = null,
                pendingRecovery = null,
                extraTurns = emptyMap()
            )
        }

        return finishGame(state, opponentId)
    }
}