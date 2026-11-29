package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*

class TokenSystem {

    fun initializeInventory(player: Player): Player {
        return player.copy(
            tokens = TurnToken.initialInventory()
        )
    }

    fun canUseToken(
        player: Player,
        tokenId: String
    ): Boolean {
        return TurnToken.fromId(tokenId) != null &&
                player.hasToken(tokenId)
    }

    fun consumeToken(
        player: Player,
        tokenId: String
    ): Player? {

        if (!canUseToken(player, tokenId)) {
            return null
        }

        val quantity = player.getTokenQuantity(tokenId)

        return player.copy(
            tokens = player.tokens +
                    (tokenId to quantity - 1)
        )
    }

    fun isInventoryEmpty(player: Player): Boolean {
        return TurnToken.getAll().none {
            player.hasToken(it.id)
        }
    }

    fun replenishInventory(player: Player): Player {

        val inventory = TurnToken.initialInventory()
            .toMutableMap()

        if (player.hasJoker(Joker.NavalEconomy.id)) {
            val id = TurnToken.BasicAttack.id

            inventory[id] = (inventory[id] ?: 0) + 1
        }

        if (player.hasJoker(Joker.TacticalReload.id)) {
            val id = TurnToken.DoubleAttack.id

            inventory[id] = (inventory[id] ?: 0) + 1
        }

        return player.copy(
            tokens = inventory.toMap()
        )
    }

    fun replenishIfEmpty(player: Player): Player {

        return if (isInventoryEmpty(player)) {
            replenishInventory(player)
        } else {
            player
        }
    }

    fun addTokens(
        player: Player,
        tokenId: String,
        quantity: Int
    ): Player {

        require(quantity > 0)
        require(TurnToken.fromId(tokenId) != null)

        val current = player.getTokenQuantity(tokenId)

        require(current <= Int.MAX_VALUE - quantity)

        return player.copy(
            tokens = player.tokens +
                    (tokenId to current + quantity)
        )
    }
}