package com.caos.batallanaval.domain.model

enum class SpecialMechanicType(
    val displayName: String,
    val description: String
) {

    NEW_LIFE(
        "Nueva Vida",
        "Recupera el último barco destruido y reinicia el tablero enemigo."
    ),

    REINFORCEMENT(
        "Refuerzo",
        "Entrega fichas de ataque adicionales."
    ),

    RADAR(
        "Radar",
        "Permite explorar una zona del tablero enemigo."
    ),

    REPAIR(
        "Reparación",
        "Desplaza un barco para reparar un impacto en uno de sus extremos."
    ),

    DOUBLE_TURN(
        "Doble turno",
        "Permite realizar un ataque adicional antes de ceder el turno."
    )
}

data class SpecialMechanic(
    val type: SpecialMechanicType,
    val isAvailable: Boolean = true,
    val isUsed: Boolean = false
) {

    val canBeUsed: Boolean
        get() = isAvailable && !isUsed

    fun markAsUsed(): SpecialMechanic {
        return copy(
            isAvailable = false,
            isUsed = true
        )
    }

    fun disable(): SpecialMechanic {
        return copy(
            isAvailable = false
        )
    }

    fun reset(): SpecialMechanic {
        return copy(
            isAvailable = true,
            isUsed = false
        )
    }
}