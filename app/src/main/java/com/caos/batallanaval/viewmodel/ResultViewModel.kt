package com.caos.batallanaval.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caos.batallanaval.domain.model.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class MatchResult(val winnerName: String?, val won: Boolean, val remainingShips: Int, val enemyShipsSunk: Int)

class ResultViewModel(private val session: GameSession = GameSession.preview()) : ViewModel() {
    val state = session.state
    val result = state.map { s ->
        if (s == null || !s.isGameOver) null else MatchResult(
            s.winnerId?.let { s.players[it]?.name }, s.winnerId == session.playerId,
            s.getBoard(session.playerId)?.remainingShipsCount ?: 0,
            s.getOpponentBoard(session.playerId)?.sunkShipsCount ?: 0
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
