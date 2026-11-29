package com.caos.batallanaval.domain.model

data class Player(
    val id: String,
    val name: String,
    val isCpu: Boolean = false,
    val isReady: Boolean = false,
    val tokens: Map<String, Int> = emptyMap(),
    val activeJokers: Set<String> = emptySet(),
    val usedMechanics: Set<SpecialMechanicType> = emptySet()
) {
    init {
        require(id.isNotBlank()) {
            "Player ID cannot be empty"
        }

        require(name.isNotBlank()) {
            "Player name cannot be empty"
        }

        require(tokens.values.all { it >= 0 }) {
            "Token quantities cannot be negative"
        }
    }

    fun getTokenQuantity(tokenId: String): Int {
        return tokens[tokenId] ?: 0
    }

    fun hasToken(tokenId: String): Boolean {
        return getTokenQuantity(tokenId) > 0
    }

    fun hasJoker(jokerId: String): Boolean {
        return jokerId in activeJokers
    }

    fun hasUsedMechanic(
        mechanic: SpecialMechanicType
    ): Boolean {
        return mechanic in usedMechanics
    }
}