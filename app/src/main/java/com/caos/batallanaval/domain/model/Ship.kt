package com.caos.batallanaval.domain.model

enum class ShipType(
    val displayName: String,
    val size: Int
) {
    CARRIER("Portaaviones", 5),
    BATTLESIP("Acorazado", 4),
    CRUISER("Crucero", 3),
    SUBMARINE("Submarino", 3),
    DESTROYS("Destructor", 2)
}

enum class Orientation {
    HORIZONTAL,
    VERTICAL
}

data class Ship(
    val id: String,
    val type: ShipType,
    val orientation: Orientation = Orientation.HORIZONTAL,
    val positions: List<Coordinate> = emptyList(),
    val hits: MutableSet<Coordinate> = mutableSetOf()
) {

    init {
        require(id.isNotBlank()) {
            "Ship ID cannot be empty"
        }
    }

    val size: Int
        get() = type.size

    val isPlaced: Boolean
        get() = positions.size == size &&
                positions.distinct().size == size

    val remainingHealth: Int
        get() = size - positions.count { it in hits }

    val isDamaged: Boolean
        get() = remainingHealth < size

    val isSunk: Boolean
        get() = isPlaced && remainingHealth == 0

    fun occupies(coordinate: Coordinate): Boolean {
        return coordinate in positions
    }

    fun hasHit(coordinate: Coordinate): Boolean {
        return coordinate in hits
    }

    fun receiveHit(coordinate: Coordinate): Ship {
        if (!occupies(coordinate) || hasHit(coordinate)) {
            return this
        }

        return copy(
            hits = (hits + coordinate).toMutableSet()
        )
    }

    fun repairHit(coordinate: Coordinate): Ship {
        if (!hasHit(coordinate) || isSunk) {
            return this
        }

        return copy(
            hits = (hits - coordinate).toMutableSet()
        )
    }

    fun resetDamage(): Ship {
        return copy(
            hits = mutableSetOf()
        )
    }

    fun resetPlacement(): Ship {
        return copy(
            positions = emptyList(),
            hits = mutableSetOf()
        )
    }
}