package com.caos.batallanaval.domain.model

sealed class TurnToken(
    val id: String,
    val name: String,
    val description: String,
    val initialQuantity: Int
) {

    abstract fun getTargetCoordinates(
        target: Coordinate
    ): List<Coordinate>

    object BasicAttack : TurnToken(
        id = "basic_attack",
        name = "Ataque estándar",
        description = "Ataca una casilla del tablero enemigo.",
        initialQuantity = 4
    ) {
        override fun getTargetCoordinates(
            target: Coordinate
        ): List<Coordinate> {
            return listOf(target)
        }
    }

    object DoubleAttack : TurnToken(
        id = "double_attack",
        name = "Ataque doble",
        description = "Ataca dos casillas horizontales consecutivas.",
        initialQuantity = 2
    ) {
        override fun getTargetCoordinates(
            target: Coordinate
        ): List<Coordinate> {
            return listOf(
                target,
                target.offset(0, 1)
            )
        }
    }

    object CrossAttack : TurnToken(
        id = "cross_attack",
        name = "Ataque cruzado",
        description = "Ataca una casilla y sus cuatro vecinas.",
        initialQuantity = 1
    ) {
        override fun getTargetCoordinates(
            target: Coordinate
        ): List<Coordinate> {
            return listOf(
                target,
                target.offset(-1, 0),
                target.offset(1, 0),
                target.offset(0, -1),
                target.offset(0, 1)
            )
        }
    }

    companion object {

        fun getAll(): List<TurnToken> {
            return listOf(
                BasicAttack,
                DoubleAttack,
                CrossAttack
            )
        }

        fun fromId(id: String): TurnToken? {
            return getAll().find { it.id == id }
        }

        fun initialInventory(): Map<String, Int> {
            return getAll().associate {
                it.id to it.initialQuantity
            }
        }
    }
}