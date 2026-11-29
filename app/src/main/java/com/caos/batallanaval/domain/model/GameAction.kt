package com.caos.batallanaval.domain.model

sealed class GameAction {

    abstract val playerId: String

    data class PlaceShip(
        override val playerId: String,
        val shipId: String,
        val shipType: ShipType,
        val coordinate: Coordinate,
        val orientation: Orientation
    ) : GameAction()

    data class RemoveShip(
        override val playerId: String,
        val shipId: String
    ) : GameAction()

    data class ConfirmPlacement(
        override val playerId: String
    ) : GameAction()

    data class Attack(
        override val playerId: String,
        val tokenId: String,
        val target: Coordinate
    ) : GameAction()

    data class ActivateMechanic(
        override val playerId: String,
        val mechanic: SpecialMechanicType,
        val target: Coordinate? = null,
        val shipId: String? = null
    ) : GameAction()

    data class RecoverShip(
        override val playerId: String,
        val coordinate: Coordinate,
        val orientation: Orientation
    ) : GameAction()

    data class DeclineNewLife(
        override val playerId: String
    ) : GameAction()

    data class AbandonGame(
        override val playerId: String
    ) : GameAction()
}