package com.caos.batallanaval.domain.model

import kotlin.math.abs

data class Coordinate(
    val row: Int,
    val col: Int
) {

    fun isWithinBounds(boardSize: Int = 10): Boolean {
        return row in 0 until boardSize &&
                col in 0 until boardSize
    }

    fun offset(
        rowOffset: Int,
        colOffset: Int
    ): Coordinate {
        return Coordinate(
            row = row + rowOffset,
            col = col + colOffset
        )
    }

    fun orthogonalNeighbors(
        boardSize: Int = 10
    ): List<Coordinate> {
        return listOf(
            offset(-1, 0),
            offset(1, 0),
            offset(0, -1),
            offset(0, 1)
        ).filter { it.isWithinBounds(boardSize) }
    }

    fun adjacentNeighbors(
        boardSize: Int = 10
    ): List<Coordinate> {
        return listOf(
            offset(-1, -1),
            offset(-1, 0),
            offset(-1, 1),
            offset(0, -1),
            offset(0, 1),
            offset(1, -1),
            offset(1, 0),
            offset(1, 1)
        ).filter { it.isWithinBounds(boardSize) }
    }

    fun isAdjacentTo(other: Coordinate): Boolean {
        val rowDistance = abs(row - other.row)
        val colDistance = abs(col - other.col)

        return rowDistance + colDistance == 1
    }
}