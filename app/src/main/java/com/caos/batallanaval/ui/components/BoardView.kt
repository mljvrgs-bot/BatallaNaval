package com.caos.batallanaval.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caos.batallanaval.domain.model.*

@Composable
fun BoardView(board: Board, hideShips: Boolean = false, enabled: Boolean = true, revealed: Set<Coordinate> = emptySet(), onCellClick: (Coordinate) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(4.dp)) {
        for (r in 0 until board.size) Row(Modifier.fillMaxWidth()) {
            for (c in 0 until board.size) {
                val coord = Coordinate(r,c)
                val original = board.getCell(coord)?.state ?: CellState.EMPTY
                val state = if (hideShips && original == CellState.SHIP && coord !in revealed) CellState.EMPTY else original
                val color = when (state) {
                    CellState.EMPTY -> Color(0xFF1E293B)
                    CellState.SHIP -> Color(0xFF3B82F6)
                    CellState.WATER -> Color(0xFF0284C7)
                    CellState.HIT -> Color(0xFFEF4444)
                    CellState.SUNK_SHIP -> Color(0xFF7F1D1D)
                }
                Box(Modifier.weight(1f).aspectRatio(1f).padding(1.dp).background(color)
                    .border(1.dp, if (coord in revealed) Color.Yellow else Color(0xFF334155))
                    .clickable(enabled = enabled) { onCellClick(coord) }
                    .semantics { contentDescription = "${r+1}, ${c+1}: ${state.name}" }, contentAlignment = Alignment.Center) {
                    if (state == CellState.WATER) Text("•", color = Color.White, fontSize = 12.sp)
                    if (state == CellState.HIT || state == CellState.SUNK_SHIP) Text("×", color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}
