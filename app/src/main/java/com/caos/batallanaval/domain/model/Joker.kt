package com.caos.batallanaval.domain.model

sealed class Joker(
    val id: String,
    val name: String,
    val description: String
) {

    object ImprovedArtillery : Joker(
        id = "improved_artillery",
        name = "Artillería mejorada",
        description = "Añade una casilla adyacente al ataque estándar."
    )

    object NavalEconomy : Joker(
        id = "naval_economy",
        name = "Economía naval",
        description = "Añade una ficha de ataque estándar al reponer el inventario."
    )

    object TacticalReload : Joker(
        id = "tactical_reload",
        name = "Recarga táctica",
        description = "Añade una ficha de ataque doble al reponer el inventario."
    )

    companion object {

        fun getAll(): List<Joker> {
            return listOf(
                ImprovedArtillery,
                NavalEconomy,
                TacticalReload
            )
        }

        fun fromId(id: String): Joker? {
            return getAll().find { it.id == id }
        }
    }
}