package com.caos.batallanaval.domain.model

data class GameState(
    val gameId: String = "",
    val mode: GameMode = GameMode.LOCAL,
    val players: Map<String, Player> = emptyMap(),
    val boards: Map<String, Board> = emptyMap(),
    val currentTurnPlayerId: String? = null,
    val phase: GamePhase = GamePhase.PLACEMENT,
    val selectedMechanics: List<SpecialMechanicType> = emptyList(),
    val pendingRecovery: PendingRecovery? = null,
    val winnerId: String? = null,
    val extraTurns: Map<String, Int> = emptyMap(),
    val revealedCoordinates: Map<String, Set<Coordinate>> = emptyMap(),
    val revision: Long = 0L
) {

    companion object {
        const val LOCAL_PLAYER_ID = "local_player"
        const val CPU_PLAYER_ID = "cpu"
    }

    init {
        require(players.size <= 2) {
            "A game cannot have more than two players"
        }

        require(players.all { (id, player) ->
            id == player.id
        }) {
            "Player identifiers must match map keys"
        }

        require(boards.keys.all { it in players }) {
            "Every board must belong to a player"
        }

        require(
            currentTurnPlayerId == null ||
                    currentTurnPlayerId in players
        ) {
            "Current turn must belong to a player"
        }

        require(selectedMechanics.size <= 3) {
            "A game cannot have more than three mechanics"
        }

        require(
            selectedMechanics.distinct().size ==
                    selectedMechanics.size
        ) {
            "Selected mechanics cannot be duplicated"
        }

        require(extraTurns.values.all { it >= 0 })

        require(extraTurns.keys.all { it in players })

        require(revealedCoordinates.keys.all { it in players })

        require(revision >= 0)
    }

    // Temporary compatibility with the existing repository

    val isLocal: Boolean
        get() = mode == GameMode.LOCAL

    val isGameOver: Boolean
        get() = phase == GamePhase.FINISHED

    val isPlayerTurn: Boolean
        get() = currentTurnPlayerId == LOCAL_PLAYER_ID

    constructor(
        gameId: String,
        isLocal: Boolean,
        isPlayerTurn: Boolean = true,
        isGameOver: Boolean = false,
        winnerId: String? = null
    ) : this(
        gameId = gameId,
        mode = if (isLocal) {
            GameMode.LOCAL
        } else {
            GameMode.ONLINE
        },
        players = if (isLocal) {
            mapOf(
                LOCAL_PLAYER_ID to Player(
                    id = LOCAL_PLAYER_ID,
                    name = "Player"
                ),
                CPU_PLAYER_ID to Player(
                    id = CPU_PLAYER_ID,
                    name = "CPU",
                    isCpu = true
                )
            )
        } else {
            emptyMap()
        },
        currentTurnPlayerId = when {
            isGameOver -> null
            !isLocal -> null
            isPlayerTurn -> LOCAL_PLAYER_ID
            else -> CPU_PLAYER_ID
        },
        phase = when {
            isGameOver -> GamePhase.FINISHED
            isLocal -> GamePhase.PLACEMENT
            else -> GamePhase.WAITING
        },
        winnerId = winnerId
    )

    val playerCount: Int
        get() = players.size

    val allPlayersReady: Boolean
        get() = players.size == 2 &&
                players.values.all { it.isReady } &&
                players.keys.all {
                    boards[it]?.isFleetComplete == true
                }

    fun getPlayer(playerId: String): Player? {
        return players[playerId]
    }

    fun getBoard(playerId: String): Board? {
        return boards[playerId]
    }

    fun getOpponentId(playerId: String): String? {
        if (playerId !in players) {
            return null
        }

        return players.keys.firstOrNull {
            it != playerId
        }
    }

    fun getOpponent(playerId: String): Player? {
        val opponentId = getOpponentId(playerId)
            ?: return null

        return players[opponentId]
    }

    fun getOpponentBoard(playerId: String): Board? {
        val opponentId = getOpponentId(playerId)
            ?: return null

        return boards[opponentId]
    }

    fun getCurrentPlayer(): Player? {
        return currentTurnPlayerId?.let {
            players[it]
        }
    }

    fun isTurnOf(playerId: String): Boolean {
        return playerId in players &&
                currentTurnPlayerId == playerId &&
                phase == GamePhase.BATTLE
    }

    fun hasMechanic(
        mechanic: SpecialMechanicType
    ): Boolean {
        return mechanic in selectedMechanics
    }

    fun canUseMechanic(
        playerId: String,
        mechanic: SpecialMechanicType
    ): Boolean {
        val player = getPlayer(playerId)
            ?: return false

        return !isGameOver &&
                hasMechanic(mechanic) &&
                !player.hasUsedMechanic(mechanic)
    }

    fun updatePlayer(player: Player): GameState {
        require(player.id in players) {
            "Player does not belong to this game"
        }

        return copy(
            players = players + (player.id to player)
        )
    }

    fun updateBoard(
        playerId: String,
        board: Board
    ): GameState {
        require(playerId in players) {
            "Player does not belong to this game"
        }

        return copy(
            boards = boards + (playerId to board)
        )
    }

    fun nextRevision(): GameState {
        return copy(revision = revision + 1)
    }
}