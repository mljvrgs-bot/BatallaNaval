package com.caos.batallanaval.domain.model

data class PendingRecovery(
    val playerId: String,
    val opponentId: String,
    val ship: Ship,
    val isActivated: Boolean = false,
    val opponentPlacementConfirmed: Boolean = false,
    val recoveredShipPlaced: Boolean = false
) {

    init {
        require(playerId.isNotBlank())
        require(opponentId.isNotBlank())
        require(playerId != opponentId)
        require(!opponentPlacementConfirmed || isActivated)
        require(!recoveredShipPlaced || isActivated)
    }

    val isComplete: Boolean
        get() = isActivated &&
                opponentPlacementConfirmed &&
                recoveredShipPlaced

    fun activate(): PendingRecovery {
        return copy(isActivated = true)
    }

    fun confirmOpponentPlacement(): PendingRecovery {
        return copy(opponentPlacementConfirmed = true)
    }

    fun confirmRecoveredShipPlacement(): PendingRecovery {
        return copy(recoveredShipPlaced = true)
    }
}